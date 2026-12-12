using FixNear.Features.Warranties.DTOs;
using FixNear.Infrastructure.Security;
using System.Data;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Warranties;
using FixNear.Infrastructure.Persistence;
using System.Security.Claims;
using FixNear.Features.Warranties.Interfaces;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Warranties.Services;

public sealed partial class WarrantyService : IWarrantyService
{
    private readonly FixNearDbContext db;

    public WarrantyService(FixNearDbContext db) => this.db = db;

    // Chính sách bảo hành theo danh mục cửa hàng.
    public async Task<WarrantyResult> ListPolicies(ClaimsPrincipal user, int shopId, int page = 1, int pageSize = 20, int kind = 1)
    {
        if (!user.IsInRole("4") && !await Access.Shops(db, user.UserId()).AnyAsync(m => m.ShopId == shopId))
            return NotFound();

        if (kind is not (1 or 2 or 3))
            return BadRequest();

        (page, pageSize) = Access.Page(page, pageSize);

        var q = kind switch
        {
            1 => db.ShopService
                .Where(x => x.ShopId == shopId)
                .Select(x => new
                {
                    catalogId = x.ServiceId,
                    name = x.Service.ServiceName,
                    x.WarrantyDays,
                    x.WarrantyTerms,
                    x.IsActive
                }),
            2 => db.ShopRepairItem
                .Where(x => x.ShopId == shopId)
                .Select(x => new
                {
                    catalogId = x.RepairItemId,
                    name = x.RepairItem.ItemName,
                    x.WarrantyDays,
                    x.WarrantyTerms,
                    x.IsActive
                }),
            _ => db.ShopRepairPart
                .Where(x => x.ShopId == shopId)
                .Select(x => new
                {
                    catalogId = x.RepairPartId,
                    name = x.RepairPart.PartName,
                    x.WarrantyDays,
                    x.WarrantyTerms,
                    x.IsActive
                })
        };

        return Ok(new
        {
            kind,
            page,
            pageSize,
            total = await q.CountAsync(),
            items = await q.OrderBy(x => x.catalogId)
                .Skip((page - 1) * pageSize)
                .Take(pageSize)
                .ToListAsync()
        });
    }

    public async Task<WarrantyResult> Set(ClaimsPrincipal user, int shopId, int kind, int catalogId, WarrantyPolicyInput dto)
    {
        if (!user.IsInRole("2")) return Forbidden();
        if (kind is not (1 or 2 or 3) || dto.Days is < 0 or > 3650 || dto.Days > 0 && string.IsNullOrWhiteSpace(dto.Terms))
            return BadRequest(new { message = "Bảo hành có thời hạn phải có điều khoản." });

        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);

        if (!await Access.CanOperate(db, user.UserId(), shopId))
            return NotFound();

        var terms = dto.Days == 0 ? null : dto.Terms?.Trim();

        if (kind == 1)
        {
            var x = await db.ShopService.SingleOrDefaultAsync(x =>
                x.ShopId == shopId && x.ServiceId == catalogId && x.IsActive);

            if (x == null)
                return NotFound();

            x.WarrantyDays = dto.Days;
            x.WarrantyTerms = terms;
        }
        else if (kind == 2)
        {
            var x = await db.ShopRepairItem.SingleOrDefaultAsync(x =>
                x.ShopId == shopId && x.RepairItemId == catalogId && x.IsActive);

            if (x == null)
                return NotFound();

            x.WarrantyDays = dto.Days;
            x.WarrantyTerms = terms;
        }
        else
        {
            var x = await db.ShopRepairPart.SingleOrDefaultAsync(x =>
                x.ShopId == shopId && x.RepairPartId == catalogId && x.IsActive);

            if (x == null)
                return NotFound();

            x.WarrantyDays = dto.Days;
            x.WarrantyTerms = terms;
        }

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new
        {
            shopId,
            kind,
            catalogId,
            warrantyDays = dto.Days,
            warrantyTerms = terms
        });
    }

    private IQueryable<Warranty> WarrantyScope(ClaimsPrincipal user)
    {
        var uid = user.UserId();

        if (user.IsInRole("4"))
            return db.Warranty;

        if (user.IsInRole("1"))
            return db.Warranty.Where(w => w.RepairRequest.Customer.UserId == uid);

        if (!user.IsInRole("2")) return db.Warranty.Where(w => false);
        var shops = Access.Shops(db, uid);
        var today = Today();

        return db.Warranty.Where(w => shops.Any(s =>
            s.ShopId == w.RepairRequest.ShopId &&
            (w.CreatedAt >= s.JoinedAt ||
             (w.Status == 1 && w.EndDate >= today) ||
             w.WarrantyRequest.Any(r => r.Status >= 1 && r.Status <= 4))));
    }

    // Các kết quả nghiệp vụ được chuyển thành HTTP tại Controller.
    private static WarrantyResult Ok(object value) => new WarrantyResult
    {
        StatusCode = 200,
        Body = value
    };
    private static WarrantyResult NotFound() => new WarrantyResult
    {
        StatusCode = 404,
        Body = new { message = "Không tìm thấy hoặc không có quyền truy cập." }
    };
    private static WarrantyResult BadRequest(object? value = null) => new WarrantyResult
    {
        StatusCode = 400,
        Body = value ?? new { message = "Dữ liệu không hợp lệ." }
    };
    private static WarrantyResult Conflict(object value) => new WarrantyResult
    {
        StatusCode = 409,
        Body = value
    };
    private static WarrantyResult Forbidden() => new WarrantyResult
    {
        StatusCode = 403,
        Body = new { message = "Vai trò không có quyền thực hiện thao tác." }
    };

    private static string StatusLabel(int status) => (WarrantyRequestStatus)status switch
    {
        WarrantyRequestStatus.Open => "chờ tiếp nhận",
        WarrantyRequestStatus.Assigned => "đã phân công",
        WarrantyRequestStatus.InProgress => "đang bảo hành",
        WarrantyRequestStatus.TechnicianCompleted => "đã hoàn thành kỹ thuật",
        WarrantyRequestStatus.Resolved => "đã nghiệm thu",
        WarrantyRequestStatus.Rejected => "đã từ chối",
        WarrantyRequestStatus.Cancelled => "đã hủy",
        _ => "không xác định"
    };

    private static DateOnly Today() => DateOnly.FromDateTime(DateTime.UtcNow.AddHours(7));

    private IQueryable<Warranty> Filter(ClaimsPrincipal user, int? shopId, int? repairRequestId, bool? active)
    {
        var q = WarrantyScope(user).AsNoTracking();

        if (shopId.HasValue)
            q = q.Where(w => w.RepairRequest.ShopId == shopId);

        if (repairRequestId.HasValue)
            q = q.Where(w => w.RepairRequestId == repairRequestId);

        var today = Today();

        if (active.HasValue)
            q = q.Where(w => (w.Status == 1 && w.StartDate <= today && w.EndDate >= today) == active.Value);

        return q;
    }

    // Danh sách phiếu bảo hành theo phạm vi quyền.
    public async Task<WarrantyResult> ListWarranties(ClaimsPrincipal user, int? shopId = null,
        int? repairRequestId = null,
        bool? active = null,
        int page = 1,
        int pageSize = 20)
    {
        (page, pageSize) = Access.Page(page, pageSize);
        var q = Filter(user, shopId, repairRequestId, active);
        var today = Today();

        var items = await q.OrderByDescending(w => w.WarrantyId)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .Select(w => new
            {
                w.WarrantyId,
                w.WarrantyCode,
                w.RepairRequestId,
                w.InvoiceId,
                w.QuoteDetailId,
                w.RepairRequest.ShopId,
                w.StartDate,
                w.EndDate,
                w.Terms,
                w.Status,
                isActive = w.Status == 1 && w.StartDate <= today && w.EndDate >= today
            })
            .ToListAsync();

        return Ok(new { page, pageSize, total = await q.CountAsync(), items });
    }

    public async Task<WarrantyResult> WarrantyDetail(ClaimsPrincipal user, int id)
    {
        var today = Today();

        var w = await WarrantyScope(user).AsNoTracking()
            .Where(w => w.WarrantyId == id)
            .Select(w => new
            {
                w.WarrantyId,
                w.WarrantyCode,
                w.RepairRequestId,
                w.InvoiceId,
                w.QuoteDetailId,
                w.RepairRequest.ShopId,
                w.StartDate,
                w.EndDate,
                w.Terms,
                w.Status,
                isActive = w.Status == 1 && w.StartDate <= today && w.EndDate >= today
            })
            .SingleOrDefaultAsync();

        if (w == null)
            return NotFound();

        var covered = await db.QuoteDetail.AsNoTracking()
            .Where(d => d.QuoteDetailId == w.QuoteDetailId)
            .Select(d => new
            {
                d.ItemType,
                d.ServiceRefId,
                d.RepairItemRefId,
                d.RepairPartRefId,
                d.Description,
                d.Quantity,
                d.WarrantyDays
            })
            .SingleOrDefaultAsync();

        var requests = await db.WarrantyRequest.AsNoTracking()
            .Where(r => r.WarrantyId == id)
            .Select(r => new
            {
                r.WarrantyRequestId,
                r.Status,
                r.IssueDescription,
                r.RepairMethod,
                r.AddressId,
                r.InspectionCovered,
                r.InspectionNote,
                r.InspectedAt,
                r.CustomerAccepted,
                r.CustomerFeedback,
                r.CustomerRespondedAt,
                r.TechnicianId,
                r.CreatedAt,
                r.UpdatedAt
            })
            .ToListAsync();

        return Ok(new { warranty = w, covered, requests });
    }

    // Tiếp nhận yêu cầu của khách trong thời hạn hiệu lực.
    public async Task<WarrantyResult> CreateRequest(ClaimsPrincipal user, int id, WarrantyClaimInput dto)
    {
        if (!user.IsInRole("1")) return Forbidden();
        if (string.IsNullOrWhiteSpace(dto.IssueDescription) || dto.IssueDescription.Trim().Length is < 10 or > 2000)
            return BadRequest();

        var uid = user.UserId();
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);

        var w = await WarrantyScope(user)
            .Include(w => w.RepairRequest)
            .SingleOrDefaultAsync(w => w.WarrantyId == id);

        if (w == null)
            return NotFound();

        var today = Today();

        if (w.Status != 1 || today < w.StartDate || today > w.EndDate)
            return Conflict(new { message = "Phiếu bảo hành không còn hiệu lực." });

        if (await db.WarrantyRequest.AnyAsync(r => r.WarrantyId == id && r.Status >= 1 && r.Status <= 4))
            return Conflict(new { message = "Phiếu đã có yêu cầu đang xử lý." });

        // Địa chỉ bảo hành là lựa chọn mới của khách, không mặc nhiên lấy địa chỉ đơn gốc.
        if (dto.RepairMethod is not (1 or 2) || (dto.RepairMethod == 2 && dto.AddressId.HasValue))
            return BadRequest(new { message = "Hình thức hoặc địa chỉ bảo hành không hợp lệ." });
        if (dto.RepairMethod == 1 && !await db.Address.AnyAsync(a =>
            a.AddressId == dto.AddressId && a.CustomerId == w.RepairRequest.CustomerId &&
            a.OwnerType == (int)RoleType.Customer &&
            a.SupersededByAddressId == null && !a.IsLocked))
            return BadRequest(new { message = "Chọn địa chỉ đang sử dụng của bạn." });
        if (await db.Shop.AnyAsync(s => s.ShopId == w.RepairRequest.ShopId && s.Status == (int)ShopStatus.Closed))
            return Conflict(new { message = "Cửa hàng đã đóng. Vui lòng liên hệ hỗ trợ." });

        var now = DateTime.UtcNow;
        var r = new WarrantyRequest
        {
            WarrantyId = id,
            CustomerId = w.RepairRequest.CustomerId,
            IssueDescription = dto.IssueDescription.Trim(),
            RepairMethod = dto.RepairMethod,
            AddressId = dto.AddressId,
            Status = (int)WarrantyRequestStatus.Open,
            CreatedAt = now
        };

        db.WarrantyRequest.Add(r);
        await db.SaveChangesAsync();

        db.WarrantyHistory.Add(new WarrantyHistory
        {
            WarrantyRequestId = r.WarrantyRequestId,
            ChangedByUserId = uid,
            NewStatus = 1,
            Note = "Khách hàng gửi yêu cầu bảo hành",
            CreatedAt = now
        });

        await Access.Notify(
            db,
            await Access.ShopUsers(db, w.RepairRequest.ShopId),
            "Yêu cầu bảo hành mới",
            "Có yêu cầu bảo hành cần tiếp nhận.", (int)NotificationRefType.WarrantyRequest, r.WarrantyRequestId);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new { r.WarrantyRequestId, r.WarrantyId, r.Status });
    }

    private IQueryable<WarrantyRequest> RequestScope(ClaimsPrincipal user)
    {
        var uid = user.UserId();

        if (user.IsInRole("4"))
            return db.WarrantyRequest;

        if (user.IsInRole("1"))
            return db.WarrantyRequest.Where(r => r.Customer.UserId == uid);

        if (user.IsInRole("3"))
            return db.WarrantyRequest.Where(r => db.TechnicianShop.Any(t =>
                t.TechnicianId == r.TechnicianId &&
                t.Technician.UserId == uid &&
                t.ShopId == r.Warranty.RepairRequest.ShopId &&
                t.Status == TechnicianShopStatus.Active &&
                t.LeftAt == null &&
                t.Technician.IsVerified &&
                t.Technician.User.Status == 1));

        if (!user.IsInRole("2")) return db.WarrantyRequest.Where(r => false);
        var shops = Access.Shops(db, uid);

        return db.WarrantyRequest.Where(r => shops.Any(s =>
            s.ShopId == r.Warranty.RepairRequest.ShopId &&
            (r.CreatedAt >= s.JoinedAt || (r.Status >= 1 && r.Status <= 4))));
    }

    // Tra cứu yêu cầu theo vai trò và phạm vi cửa hàng.
    public async Task<WarrantyResult> ListRequests(ClaimsPrincipal user, int? shopId = null, int? status = null, int page = 1, int pageSize = 20)
    {
        (page, pageSize) = Access.Page(page, pageSize);
        var q = RequestScope(user).AsNoTracking();

        if (shopId.HasValue)
            q = q.Where(r => r.Warranty.RepairRequest.ShopId == shopId);

        if (status.HasValue)
            q = q.Where(r => r.Status == status);

        var items = await q.OrderByDescending(r => r.WarrantyRequestId)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .Select(r => new
            {
                r.WarrantyRequestId,
                r.WarrantyId,
                r.Warranty.WarrantyCode,
                r.Warranty.RepairRequest.ShopId,
                r.IssueDescription,
                r.RepairMethod,
                r.AddressId,
                r.InspectionCovered,
                r.InspectionNote,
                r.InspectedAt,
                r.CustomerAccepted,
                r.CustomerFeedback,
                r.CustomerRespondedAt,
                r.TechnicianId,
                r.Status,
                r.CreatedAt,
                r.UpdatedAt
            })
            .ToListAsync();

        return Ok(new { page, pageSize, total = await q.CountAsync(), items });
    }

    public async Task<WarrantyResult> RequestDetail(ClaimsPrincipal user, int id)
    {
        var r = await RequestScope(user).AsNoTracking()
            .Where(r => r.WarrantyRequestId == id)
            .Select(r => new
            {
                r.WarrantyRequestId,
                r.WarrantyId,
                r.Warranty.WarrantyCode,
                r.Warranty.RepairRequestId,
                r.Warranty.RepairRequest.ShopId,
                r.CustomerId,
                CustomerName = r.Customer.User.FullName,
                r.Warranty.InvoiceId,
                r.Warranty.Terms,
                r.Warranty.StartDate,
                r.Warranty.EndDate,
                OriginalRepairMethod = r.Warranty.RepairRequest.RepairMethod,
                r.Warranty.QuoteDetailId,
                r.IssueDescription,
                r.RepairMethod,
                r.AddressId,
                r.InspectionCovered,
                r.InspectionNote,
                r.InspectedAt,
                r.CustomerAccepted,
                r.CustomerFeedback,
                r.CustomerRespondedAt,
                r.TechnicianId,
                r.Status,
                r.CreatedAt,
                r.UpdatedAt
            })
            .SingleOrDefaultAsync();

        if (r == null)
            return NotFound();

        var history = await db.WarrantyHistory.AsNoTracking()
            .Where(h => h.WarrantyRequestId == id)
            .OrderBy(h => h.WarrantyHistoryId)
            .Select(h => new
            {
                h.WarrantyHistoryId,
                h.ChangedByUserId,
                h.OldStatus,
                h.NewStatus,
                h.Note,
                h.CreatedAt
            })
            .ToListAsync();

        // Chỉ đọc thông tin hạng mục và địa chỉ sau khi kiểm tra RequestScope.
        var covered = await db.QuoteDetail.AsNoTracking()
            .Where(d => d.QuoteDetailId == r.QuoteDetailId)
            .Select(d => new { d.ItemType, d.ServiceRefId, d.RepairItemRefId,
                d.RepairPartRefId, d.Description, d.Quantity, d.WarrantyDays, d.WarrantyTerms })
            .SingleOrDefaultAsync();
        var address = await db.Address.AsNoTracking()
            .Where(a => a.AddressId == r.AddressId && a.CustomerId == r.CustomerId)
            .Select(a => new { a.AddressId, a.AddressLine, a.ProvinceId, a.WardId })
            .SingleOrDefaultAsync();
        var schedules = await db.WarrantySchedule.AsNoTracking()
            .Where(s => s.WarrantyRequestId == id)
            .OrderByDescending(s => s.WarrantyScheduleId)
            .Select(s => new { s.WarrantyScheduleId, s.TechnicianId, s.StartTime, s.EndTime,
                s.CustomerConfirmedAt, s.CancelledAt, s.CancelReason, s.CompletedAt, s.IsCurrent })
            .ToListAsync();
        return Ok(new { request = r, history, covered, address, schedules });
    }

    public Task<WarrantyResult> Assign(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.Assigned);

    public Task<WarrantyResult> Start(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.InProgress);

    public Task<WarrantyResult> Complete(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.TechnicianCompleted);

    public Task<WarrantyResult> Resolve(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.Resolved);

    public Task<WarrantyResult> Reject(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.Rejected);

    public Task<WarrantyResult> Cancel(ClaimsPrincipal user, int id, WarrantyAction dto) => Change(user, id, dto, (int)WarrantyRequestStatus.Cancelled);

    // Chuyển trạng thái trong một transaction; ghi lịch sử và thông báo.
    private async Task<WarrantyResult> Change(ClaimsPrincipal user, int id, WarrantyAction dto, int next)
    {
        // Kiểm tra cả ở Service để tái sử dụng an toàn từ Web hoặc các luồng nội bộ.
        var requiredRole = next switch { 2 or 5 or 6 => "2", 3 or 4 => "3", 7 => "1", _ => "" };
        if (!user.IsInRole(requiredRole)) return Forbidden();
        if (string.IsNullOrWhiteSpace(dto.Note) || dto.Note.Trim().Length is < 3 or > 500)
            return BadRequest();

        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);

        var r = await RequestScope(user)
            .Include(r => r.Warranty)
            .ThenInclude(w => w.RepairRequest)
            .SingleOrDefaultAsync(r => r.WarrantyRequestId == id);

        if (r == null)
            return NotFound();

        var old = r.Status;
        var shopId = r.Warranty.RepairRequest.ShopId;

        // V13: cho phép cửa hàng hoàn tất nghĩa vụ cả trong giai đoạn Closing,
        // nhưng tuyệt đối không thao tác hồ sơ của cửa hàng đã Closed.
        if (await db.Shop.AnyAsync(s => s.ShopId == shopId && s.Status == (int)ShopStatus.Closed))
            return Conflict(new { message = "Cửa hàng đã đóng." });
        var oldTechnicianId = r.TechnicianId;
        var schedule = await db.WarrantySchedule.SingleOrDefaultAsync(s => s.WarrantyRequestId == id && s.IsCurrent);
        bool valid = next switch
        {
            2 => old is 1 or 2 or 3,
            3 => old == 2,
            4 => old == 3,
            5 => old == 4,
            6 => (old is 1 or 2) || (old == 3 && r.InspectionCovered == false),
            7 => old == 1,
            _ => false
        };

        if (!valid)
            return Conflict(new { message = "Chuyển trạng thái không hợp lệ." });

        // Hồ sơ V13 phải có kết quả kiểm tra đủ điều kiện trước khi báo cáo hoàn thành.
        // Hồ sơ V12 đang xử lý được phép hoàn tất theo quy trình cũ (RepairMethod null).
        if (next == 4 && (r.InspectionCovered == false || (r.RepairMethod.HasValue && r.InspectionCovered != true)))
            return Conflict(new { message = "Kỹ thuật viên cần báo cáo đủ điều kiện bảo hành trước khi hoàn thành." });
        if (next == 3 && (schedule != null && !schedule.CustomerConfirmedAt.HasValue ||
            schedule == null && (r.RepairMethod.HasValue || await db.WarrantySchedule.AnyAsync(s => s.WarrantyRequestId == id))))
            return Conflict(new { message = "Cần lịch hẹn đã được khách hàng xác nhận." });
        if (next == 3 && schedule != null && (schedule.StartTime > DateTime.UtcNow || schedule.EndTime <= DateTime.UtcNow))
            return Conflict(new { message = "Chưa đến hoặc đã quá giờ hẹn. Cần đề xuất lại nếu quá giờ." });

        if (next == 2)
        {
            if (!dto.TechnicianId.HasValue || !await db.TechnicianShop.AnyAsync(t =>
                t.ShopId == shopId &&
                t.TechnicianId == dto.TechnicianId &&
                t.Status == TechnicianShopStatus.Active &&
                t.LeftAt == null &&
                t.Technician.IsVerified &&
                t.Technician.User.Status == 1))
                return BadRequest(new { message = "Kỹ thuật viên không thuộc Shop hoặc chưa xác minh." });

            if (old == 2 && oldTechnicianId == dto.TechnicianId)
                return Conflict(new { message = "Kỹ thuật viên này đã được phân công." });
            r.TechnicianId = dto.TechnicianId;
            r.InspectionCovered = null;
            r.InspectionNote = null;
            r.InspectedAt = null;
            // Khi đổi người phụ trách, khách hàng phải xác nhận lịch mới.
            if (schedule != null) CloseSchedule(schedule, "Thay đổi kỹ thuật viên.", false);
        }

        var now = DateTime.UtcNow;
        r.Status = next;
        r.UpdatedAt = now;
        if (schedule != null && (next is 4 or 6 or 7))
            CloseSchedule(schedule, dto.Note.Trim(), next == 4);

        db.WarrantyHistory.Add(new WarrantyHistory
        {
            WarrantyRequestId = id,
            ChangedByUserId = user.UserId(),
            OldStatus = old,
            NewStatus = next,
            Note = next == 2 ? LimitNote($"Phân công: {oldTechnicianId?.ToString() ?? "chưa có"} → {r.TechnicianId}. {dto.Note.Trim()}") : dto.Note.Trim(),
            CreatedAt = now
        });

        var recipients = await Access.ShopUsers(db, shopId);

        recipients.Add(await db.CustomerProfile
            .Where(c => c.CustomerId == r.CustomerId)
            .Select(c => c.UserId)
            .SingleAsync());

        if (r.TechnicianId.HasValue)
            recipients.Add(await db.TechnicianProfile
                .Where(t => t.TechnicianId == r.TechnicianId)
                .Select(t => t.UserId)
                .SingleAsync());

        // Người cũ nhận thông báo riêng, không được giữ quyền truy cập hồ sơ sau khi đổi.
        if (next == 2 && oldTechnicianId.HasValue && oldTechnicianId != r.TechnicianId)
        {
            var previous = await db.TechnicianProfile.Where(t => t.TechnicianId == oldTechnicianId)
                .Select(t => t.UserId).ToListAsync();
            await Access.Notify(db, previous, "Thay đổi phân công bảo hành",
                $"Bạn không còn phụ trách yêu cầu #{id}.");
        }
        await Access.Notify(db, recipients.Where(u => u != user.UserId()),
            "Cập nhật bảo hành", $"Yêu cầu #{id}: {StatusLabel(next)}.",
            (int)NotificationRefType.WarrantyRequest, id);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new { r.WarrantyRequestId, r.Status, r.TechnicianId });
    }
}
