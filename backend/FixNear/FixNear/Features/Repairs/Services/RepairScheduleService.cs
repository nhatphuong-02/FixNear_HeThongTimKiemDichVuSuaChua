using System.Data;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Notifications;
using FixNear.Domain.Models.Repairs;
using FixNear.Features.Repairs.DTOs;
using FixNear.Features.Repairs.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Repairs.Services;

public sealed class RepairScheduleService(FixNearDbContext db) : IRepairScheduleService
{
    // Customer xác nhận đúng ID lịch đã xem, không xác nhận nhầm phiên bản mới.
    // Serializable + khóa duy nhất lịch hiện hành bảo vệ trước các thao tác đồng thời.
    public async Task<ScheduleActionResult> RespondAsync(
        int userId, int repairRequestId, int scheduleId, bool accept,
        string? reason, CancellationToken cancellationToken = default)
    {
        reason = reason?.Trim();
        if (!accept && (string.IsNullOrWhiteSpace(reason) || reason.Length > 500))
            return new ScheduleActionResult
            {
                StatusCode = 400,
                Message = "Vui lòng nhập lý do từ chối (tối đa 500 ký tự)."
            };

        await using var transaction = await db.Database.BeginTransactionAsync(
            IsolationLevel.Serializable, cancellationToken);

        var schedule = await db.RepairSchedule
            .Include(s => s.RepairRequest).ThenInclude(r => r.Customer)
            .Include(s => s.RepairRequest).ThenInclude(r => r.Shop)
            .Include(s => s.Technician)
            .SingleOrDefaultAsync(s => s.RepairScheduleId == scheduleId &&
                s.RepairRequestId == repairRequestId &&
                s.RepairRequest.Customer.UserId == userId, cancellationToken);

        if (schedule == null)
            return new ScheduleActionResult
            {
                StatusCode = 404,
                Message = "Không tìm thấy lịch của bạn."
            };

        if (!schedule.IsCurrent || schedule.CancelledAt.HasValue ||
            schedule.Status is not (1 or 2) || schedule.CustomerConfirmedAt.HasValue ||
            schedule.RepairRequest.Status != (int)RepairRequestStatus.Assigned)
            return new ScheduleActionResult
            {
                StatusCode = 409,
                Message = "Lịch không còn chờ khách hàng xác nhận."
            };

        var now = DateTime.UtcNow;
        if (accept && schedule.StartTime <= now)
            return new ScheduleActionResult
            {
                StatusCode = 409,
                Message = "Khung giờ đã qua. Vui lòng yêu cầu cửa hàng đề xuất lại."
            };

        if (accept)
        {
            // Xác minh lại phân công và tư cách kỹ thuật viên trước khi chốt lịch.
            var validAssignment = await db.RepairAssignment.AnyAsync(a =>
                a.RepairRequestId == repairRequestId && a.TechnicianId == schedule.TechnicianId &&
                a.AssignmentStatus == (int)RepairAssignmentStatus.Accepted, cancellationToken);
            var activeTechnician = await db.TechnicianShop.AnyAsync(t =>
                t.ShopId == schedule.RepairRequest.ShopId && t.TechnicianId == schedule.TechnicianId &&
                t.Status == TechnicianShopStatus.Active && t.LeftAt == null &&
                t.Technician.IsVerified && t.Technician.User.Status == 1, cancellationToken);

            if (!validAssignment || !activeTechnician || schedule.RepairRequest.Shop.Status == (int)ShopStatus.Closed)
                return new ScheduleActionResult
                {
                    StatusCode = 409,
                    Message = "Phân công hoặc cửa hàng không còn hợp lệ."
                };

            // Không cho một khách hàng xác nhận hai cuộc hẹn trùng nhau.
            if (await db.RepairSchedule.AnyAsync(s => s.RepairScheduleId != scheduleId &&
                s.RepairRequest.CustomerId == schedule.RepairRequest.CustomerId &&
                s.IsCurrent && s.CancelledAt == null && s.CustomerConfirmedAt != null &&
                s.Status != (int)RepairScheduleStatus.Completed &&
                s.StartTime < schedule.EndTime && s.EndTime > schedule.StartTime, cancellationToken))
                return new ScheduleActionResult
                {
                    StatusCode = 409,
                    Message = "Bạn đã có lịch sửa chữa trùng khung giờ."
                };

            // Không xác nhận lịch sửa chữa trùng một lịch bảo hành đã chốt.
            if (await db.WarrantySchedule.AnyAsync(s => s.IsCurrent && s.CustomerConfirmedAt != null &&
                s.WarrantyRequest.CustomerId == schedule.RepairRequest.CustomerId &&
                s.StartTime < schedule.EndTime && s.EndTime > schedule.StartTime, cancellationToken))
                return new ScheduleActionResult
                {
                    StatusCode = 409,
                    Message = "Bạn đã có lịch bảo hành trùng khung giờ."
                };

            schedule.CustomerConfirmedAt = now;
        }
        else
        {
            // Từ chối đề xuất giải phóng chỗ của kỹ thuật viên; không xóa lịch sử.
            Cancel(schedule, reason!, now);
        }

        var recipients = await GetManagersAsync(schedule.RepairRequest.ShopId, cancellationToken);
        if (accept)
        {
            recipients.Add(schedule.Technician.UserId);
            recipients.Add(userId);
        }

        await NotifyAsync(schedule, recipients, accept ? "SCHEDULE_CONFIRMED" : "SCHEDULE_CANCELLED",
            reason, cancellationToken);
        await db.SaveChangesAsync(cancellationToken);
        await transaction.CommitAsync(cancellationToken);
        return new ScheduleActionResult
        {
            StatusCode = 200,
            Message = accept ? "Đã xác nhận lịch sửa chữa." : "Đã từ chối lịch đề xuất. Cửa hàng có thể gửi lịch khác."
        };
    }

    // Owner/Manager rút lại đề xuất hoặc hủy lịch trước khi bắt đầu khảo sát.
    // Customer cần xác nhận lại nếu cửa hàng gửi một khung giờ mới.
    public async Task<ScheduleActionResult> CancelAsync(int userId, int shopId,
        int scheduleId, string reason, CancellationToken cancellationToken = default)
    {
        reason = reason?.Trim() ?? string.Empty;
        if (reason.Length is < 1 or > 500)
            return new ScheduleActionResult
            {
                StatusCode = 400,
                Message = "Lý do hủy phải từ 1 đến 500 ký tự."
            };

        await using var transaction = await db.Database.BeginTransactionAsync(
            IsolationLevel.Serializable, cancellationToken);

        var schedule = await db.RepairSchedule.Include(s => s.RepairRequest).ThenInclude(r => r.Customer)
            .Include(s => s.Technician)
            .SingleOrDefaultAsync(s => s.RepairScheduleId == scheduleId &&
                s.RepairRequest.ShopId == shopId && db.ShopMember.Any(m => m.ShopId == shopId &&
                    m.Manager.UserId == userId && m.Status == ShopMemberStatus.Active && m.LeftAt == null &&
                    (m.ShopRole == ShopRole.Owner || m.ShopRole == ShopRole.Manager)), cancellationToken);
        if (schedule == null)
            return new ScheduleActionResult
            {
                StatusCode = 404,
                Message = "Không tìm thấy lịch thuộc cửa hàng của bạn."
            };
        if (!schedule.IsCurrent || schedule.CancelledAt.HasValue || schedule.Status is not (1 or 2) ||
            schedule.RepairRequest.Status != (int)RepairRequestStatus.Assigned)
            return new ScheduleActionResult
            {
                StatusCode = 409,
                Message = "Chỉ hủy lịch trước khi bắt đầu khảo sát."
            };

        Cancel(schedule, reason, DateTime.UtcNow);
        await NotifyAsync(schedule, new[] { schedule.RepairRequest.Customer.UserId, schedule.Technician.UserId },
            "SCHEDULE_CANCELLED", reason, cancellationToken);
        await db.SaveChangesAsync(cancellationToken);
        await transaction.CommitAsync(cancellationToken);
        return new ScheduleActionResult
        {
            StatusCode = 200,
            Message = "Đã hủy lịch. Có thể gửi đề xuất mới cho khách hàng."
        };
    }

    private static void Cancel(RepairSchedule schedule, string reason, DateTime now)
    {
        schedule.Status = (int)RepairScheduleStatus.Cancelled;
        schedule.IsCurrent = false;
        schedule.CancelledAt = now;
        schedule.CancelReason = reason;
    }

    private Task<List<int>> GetManagersAsync(int shopId, CancellationToken cancellationToken) =>
        db.ShopMember.AsNoTracking().Where(m => m.ShopId == shopId && m.Status == ShopMemberStatus.Active &&
            m.LeftAt == null && (m.ShopRole == ShopRole.Owner || m.ShopRole == ShopRole.Manager))
            .Select(m => m.Manager.UserId).Distinct().ToListAsync(cancellationToken);

    // Dùng bảng thông báo và push worker có sẵn; lưu cùng transaction với lịch.
    private async Task NotifyAsync(RepairSchedule schedule, IEnumerable<int> recipients,
        string code, string? reason, CancellationToken cancellationToken)
    {
        var template = await db.NotificationTemplate.AsNoTracking()
            .SingleAsync(t => t.TemplateCode == code, cancellationToken);
        var body = (template.BodyTemplate ?? string.Empty)
            .Replace("{RequestId}", schedule.RepairRequestId.ToString())
            .Replace("{StartTime}", schedule.StartTime.AddHours(7).ToString("dd/MM/yyyy HH:mm"))
            .Replace("{Reason}", reason ?? string.Empty);
        var now = DateTime.UtcNow;
        var notification = new Notification
        {
            TemplateId = template.NotificationTemplateId,
            Title = template.Title,
            Body = body,
            RefType = (int)NotificationRefType.RepairRequest,
            RefId = schedule.RepairRequestId,
            CreatedAt = now
        };
        db.Notification.Add(notification);
        foreach (var recipient in recipients.Distinct())
            db.UserNotification.Add(new UserNotification { UserId = recipient, Notification = notification, CreatedAt = now });
    }
}
