using System.Data;
using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Warranties;
using FixNear.Features.Warranties.DTOs;
using FixNear.Infrastructure.Security;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Warranties.Services;

// Cùng WarrantyService, tách riêng nhóm lịch hẹn để dễ đọc và kiểm thử.
public sealed partial class WarrantyService
{
    // Lịch đang chờ cũng giữ chỗ cho Technician; chỉ lịch đã xác nhận
    // mới xuất hiện trong lịch chính thức của khách và kỹ thuật viên.
    public async Task<WarrantyResult> ProposeSchedule(ClaimsPrincipal user, int id, WarrantyScheduleInput dto)
    {
        if (!user.IsInRole("2")) return Forbidden();
        var start = dto.StartTime.UtcDateTime;
        var end = dto.EndTime.UtcDateTime;
        if (start <= DateTime.UtcNow || end <= start || end - start > TimeSpan.FromHours(24) || end.Year > 9998)
            return BadRequest(new { message = "Chọn khung giờ tương lai, dài tối đa 24 giờ." });

        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var r = await LoadRequest(user, id);
        if (r == null) return NotFound();
        if (r.Status != (int)WarrantyRequestStatus.Assigned || !r.TechnicianId.HasValue)
            return Conflict(new { message = "Cần phân công kỹ thuật viên trước khi đề xuất lịch." });
        if (await db.WarrantySchedule.AnyAsync(s => s.WarrantyRequestId == id && s.IsCurrent))
            return Conflict(new { message = "Hãy hủy lịch hiện hành trước khi đề xuất lại." });
        var error = await ValidateSlot(r, start, end, null, false);
        if (error != null) return Conflict(new { message = error });

        var schedule = new WarrantySchedule
        {
            WarrantyRequestId = id,
            TechnicianId = r.TechnicianId.Value,
            StartTime = start,
            EndTime = end,
            IsCurrent = true,
            CreatedAt = DateTime.UtcNow,
            CreatedByUserId = user.UserId()
        };
        db.WarrantySchedule.Add(schedule);
        AddHistory(r, user.UserId(), $"Đề xuất lịch: {start.AddHours(7):dd/MM/yyyy HH:mm} – {end.AddHours(7):dd/MM/yyyy HH:mm} (VN).");
        await Access.Notify(db, new[] { await CustomerUserId(r.CustomerId) }, "Đề xuất lịch bảo hành",
            "Cửa hàng đã đề xuất thời gian bảo hành. Vui lòng xác nhận hoặc từ chối.", (int)NotificationRefType.WarrantyRequest, id);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return new WarrantyResult
        {
            StatusCode = 201,
            Body = new { schedule.WarrantyScheduleId, schedule.WarrantyRequestId,
            schedule.TechnicianId, schedule.StartTime, schedule.EndTime, schedule.IsCurrent, schedule.CustomerConfirmedAt }
        };
    }

    // Xác nhận theo ID của đề xuất cụ thể, không chốt nhầm lịch mới sau khi đổi hẹn.
    public async Task<WarrantyResult> RespondSchedule(ClaimsPrincipal user, int id, int scheduleId, WarrantyScheduleResponseInput dto)
    {
        if (!user.IsInRole("1")) return Forbidden();
        var reason = dto.Reason?.Trim();
        if (!dto.Accept.HasValue || (dto.Accept == false && string.IsNullOrWhiteSpace(reason)))
            return BadRequest(new { message = "Chọn xác nhận hoặc từ chối kèm lý do." });
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var r = await LoadRequest(user, id);
        if (r == null) return NotFound();
        var s = await db.WarrantySchedule.SingleOrDefaultAsync(s => s.WarrantyScheduleId == scheduleId && s.WarrantyRequestId == id);
        if (s == null) return NotFound();
        if (r.Status != (int)WarrantyRequestStatus.Assigned || !s.IsCurrent || s.CustomerConfirmedAt.HasValue)
            return Conflict(new { message = "Lịch không còn chờ xác nhận." });
        if (dto.Accept == true)
        {
            if (s.StartTime <= DateTime.UtcNow || s.TechnicianId != r.TechnicianId)
                return Conflict(new { message = "Lịch đã quá hạn hoặc phân công đã thay đổi." });
            var error = await ValidateSlot(r, s.StartTime, s.EndTime, scheduleId, true);
            if (error != null) return Conflict(new { message = error });
            s.CustomerConfirmedAt = DateTime.UtcNow;
        }
        else CloseSchedule(s, reason!, false);
        AddHistory(r, user.UserId(), dto.Accept == true ? $"Khách xác nhận lịch #{scheduleId}." : $"Khách từ chối lịch #{scheduleId}: {reason}");
        var recipients = await Recipients(r);
        await Access.Notify(db, recipients.Where(x => x != user.UserId()), "Phản hồi lịch bảo hành",
            dto.Accept == true ? "Khách hàng đã xác nhận lịch." : "Khách hàng đã từ chối lịch.", (int)NotificationRefType.WarrantyRequest, id);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return Ok(new { s.WarrantyScheduleId, s.IsCurrent, s.CustomerConfirmedAt, s.CancelledAt });
    }

    // Hủy trước khi bắt đầu kiểm tra. Lưu lịch sử, giải phóng khung giờ.
    public async Task<WarrantyResult> CancelSchedule(ClaimsPrincipal user, int id, int scheduleId, WarrantyAction dto)
    {
        if (!user.IsInRole("2")) return Forbidden();
        if (string.IsNullOrWhiteSpace(dto.Note) || dto.Note.Trim().Length < 3) return BadRequest();
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var r = await LoadRequest(user, id);
        if (r == null) return NotFound();
        var s = await db.WarrantySchedule.SingleOrDefaultAsync(s => s.WarrantyScheduleId == scheduleId && s.WarrantyRequestId == id);
        if (s == null) return NotFound();
        if (r.Status != (int)WarrantyRequestStatus.Assigned || !s.IsCurrent)
            return Conflict(new { message = "Chỉ hủy lịch hiện hành trước khi bắt đầu bảo hành." });
        CloseSchedule(s, dto.Note.Trim(), false);
        AddHistory(r, user.UserId(), $"Cửa hàng hủy lịch #{scheduleId}: {dto.Note.Trim()}");
        await Access.Notify(db, (await Recipients(r)).Where(x => x != user.UserId()), "Hủy lịch bảo hành",
            "Lịch bảo hành đã bị hủy. Cửa hàng có thể đề xuất lại.", (int)NotificationRefType.WarrantyRequest, id);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return Ok(new { s.WarrantyScheduleId, s.IsCurrent, s.CancelledAt });
    }

    // Calendar chung cho Web/Mobile. Owner/Manager/Admin xem cả lịch giữ chỗ;
    // Customer/Technician xem lịch chính thức. Lịch sử đầy đủ ở RequestDetail.
    public async Task<WarrantyResult> ListSchedules(ClaimsPrincipal user, DateTimeOffset from,
        DateTimeOffset to, int? shopId = null, int page = 1, int pageSize = 20)
    {
        var start = from.UtcDateTime;
        var end = to.UtcDateTime;
        if (start == default || end <= start || end - start > TimeSpan.FromDays(93)) return BadRequest();
        (page, pageSize) = Access.Page(page, pageSize);
        var scope = RequestScope(user);
        var q = db.WarrantySchedule.AsNoTracking().Where(s => scope.Any(r => r.WarrantyRequestId == s.WarrantyRequestId) &&
            s.IsCurrent && s.StartTime < end && s.EndTime > start);
        if (shopId.HasValue) q = q.Where(s => s.WarrantyRequest.Warranty.RepairRequest.ShopId == shopId);
        if (user.IsInRole("1") || user.IsInRole("3")) q = q.Where(s => s.CustomerConfirmedAt != null);
        var items = await q.OrderBy(s => s.StartTime).ThenBy(s => s.WarrantyScheduleId)
            .Skip((page - 1) * pageSize).Take(pageSize)
            .Select(s => new { s.WarrantyScheduleId, s.WarrantyRequestId, s.TechnicianId,
                s.WarrantyRequest.Warranty.RepairRequest.ShopId, s.WarrantyRequest.Warranty.RepairRequestId,
                s.WarrantyRequest.RepairMethod, s.StartTime, s.EndTime, s.CustomerConfirmedAt,
                IsCustomerConfirmed = s.CustomerConfirmedAt.HasValue, type = "warranty" }).ToListAsync();
        return Ok(new { page, pageSize, total = await q.CountAsync(), items });
    }

    private async Task<string?> ValidateSlot(WarrantyRequest r, DateTime start, DateTime end, int? exceptId, bool confirm)
    {
        var tech = r.TechnicianId;
        var shopId = r.Warranty.RepairRequest.ShopId;
        if (await db.Shop.AnyAsync(s => s.ShopId == shopId && s.Status == (int)ShopStatus.Closed) ||
            !await db.TechnicianShop.AnyAsync(t => t.ShopId == shopId && t.TechnicianId == tech &&
                t.Status == TechnicianShopStatus.Active && t.LeftAt == null && t.Technician.IsVerified && t.Technician.User.Status == 1))
            return "Cửa hàng hoặc kỹ thuật viên không còn hợp lệ.";
        // Khi ngày hẹn đã có ca, lịch phải nằm trong ca tại đúng cửa hàng.
        var dayStart = start.AddHours(7).Date.AddHours(-7);
        var dayEnd = end.AddTicks(-1).AddHours(7).Date.AddDays(1).AddHours(-7);
        if (await db.WorkShifts.AnyAsync(w => w.TechnicianId == tech && !w.IsCancelled && w.StartUtc < dayEnd && w.EndUtc > dayStart) &&
            !await db.WorkShifts.AnyAsync(w => w.ShopId == shopId && w.TechnicianId == tech &&
            !w.IsCancelled && w.StartUtc <= start && w.EndUtc >= end))
            return "Lịch bảo hành phải nằm trong ca làm việc của kỹ thuật viên tại cửa hàng.";
        if (await db.RepairSchedule.AnyAsync(s => s.TechnicianId == tech && s.IsCurrent && s.CancelledAt == null &&
                (s.Status == (int)RepairScheduleStatus.Scheduled || s.Status == (int)RepairScheduleStatus.Rescheduled) && s.StartTime < end && s.EndTime > start) ||
            await db.WarrantySchedule.AnyAsync(s => (!exceptId.HasValue || s.WarrantyScheduleId != exceptId.Value) && s.TechnicianId == tech &&
                s.IsCurrent && s.StartTime < end && s.EndTime > start))
            return "Kỹ thuật viên đã có lịch sửa chữa hoặc bảo hành trùng giờ.";
        if (confirm && (await db.RepairSchedule.AnyAsync(s => s.RepairRequest.CustomerId == r.CustomerId && s.IsCurrent &&
                s.CancelledAt == null && s.CustomerConfirmedAt != null && (s.Status == (int)RepairScheduleStatus.Scheduled || s.Status == (int)RepairScheduleStatus.Rescheduled) &&
                s.StartTime < end && s.EndTime > start) ||
            await db.WarrantySchedule.AnyAsync(s => (!exceptId.HasValue || s.WarrantyScheduleId != exceptId.Value) && s.WarrantyRequest.CustomerId == r.CustomerId &&
                s.IsCurrent && s.CustomerConfirmedAt != null && s.StartTime < end && s.EndTime > start)))
            return "Khách hàng đã có lịch chính thức trùng giờ.";
        return null;
    }

    private static void CloseSchedule(WarrantySchedule s, string reason, bool completed)
    {
        s.IsCurrent = false;
        if (completed) s.CompletedAt = DateTime.UtcNow;
        else { s.CancelledAt = DateTime.UtcNow; s.CancelReason = LimitNote(reason); }
    }
}
