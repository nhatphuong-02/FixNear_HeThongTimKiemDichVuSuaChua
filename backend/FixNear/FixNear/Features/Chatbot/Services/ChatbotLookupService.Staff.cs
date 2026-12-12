using System.Globalization;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Shops;
using FixNear.Domain.Models.Technicians;
using FixNear.Features.Chatbot.DTOs;
using FixNear.Infrastructure.Security;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Chatbot.Services;

public sealed partial class ChatbotLookupService
{
    // Dùng chung phạm vi cửa hàng cho tra cứu và danh sách lựa chọn trên giao diện.
    private IQueryable<ShopMember> ManagementMemberships(int userId, bool partner) =>
        Access.Shops(db, userId).Where(m => partner
            ? m.ShopRole == ShopRole.Owner
            : m.ShopRole == ShopRole.Manager);

    private IQueryable<TechnicianShop> TechnicianMemberships(int? technicianId) =>
        db.TechnicianShop.Where(t => t.TechnicianId == technicianId &&
            t.Status == TechnicianShopStatus.Active && t.LeftAt == null);

    private IQueryable<Shop> ShopScope(int role, IQueryable<ShopMember> members,
        IQueryable<TechnicianShop> technicianShops) => db.Shop.AsNoTracking().Where(s =>
            role == (int)RoleType.Admin ||
            (role == (int)RoleType.Manager && members.Any(m => m.ShopId == s.ShopId)) ||
            (role == (int)RoleType.Technician && technicianShops.Any(t => t.ShopId == s.ShopId)));

    public async Task<ChatbotContextDto> ContextAsync(int userId, string? keyword, CancellationToken ct)
    {
        var role = await db.User.AsNoTracking()
            .Where(u => u.UserId == userId && u.Status == (int)UserStatus.Active)
            .Select(u => (int?)u.RoleType).SingleOrDefaultAsync(ct);
        if (!role.HasValue)
            throw new KeyNotFoundException("Không tìm thấy tài khoản đang hoạt động.");
        if (role == (int)RoleType.Customer)
            return new ChatbotContextDto { AssistantRole = "customer" };

        var partner = role == (int)RoleType.Manager && await db.ManagerProfile.AsNoTracking()
            .AnyAsync(m => m.UserId == userId && m.IsPartner, ct);
        var technicianId = role == (int)RoleType.Technician
            ? await db.TechnicianProfile.AsNoTracking().Where(t => t.UserId == userId)
                .Select(t => (int?)t.TechnicianId).SingleOrDefaultAsync(ct)
            : null;
        var query = ShopScope(role.Value, ManagementMemberships(userId, partner),
            TechnicianMemberships(technicianId));
        var search = keyword?.Trim();
        if (search?.Length > 100)
            throw new ArgumentException("Từ khóa tối đa 100 ký tự.");
        if (!string.IsNullOrEmpty(search))
            query = query.Where(s => s.ShopName.Contains(search));

        var shops = await query.OrderBy(s => s.ShopName).ThenBy(s => s.ShopId).Take(101)
            .Select(s => new ChatbotShopOptionDto
            {
                ShopId = s.ShopId,
                ShopName = s.ShopName
            }).ToListAsync(ct);
        return new ChatbotContextDto
        {
            AssistantRole = role == (int)RoleType.Admin ? "admin" :
                role == (int)RoleType.Technician ? "technician" : partner ? "partner" : "manager",
            Shops = shops.Take(100).ToList(),
            HasMore = shops.Count > 100
        };
    }

    // Quyền tra cứu chỉ đọc, lấy từ tài khoản hiện tại và quan hệ trong DB.
    // Partner và Manager cùng RoleType=2 nhưng không có cùng phạm vi cửa hàng.
    private async Task<ChatbotMessageResponseDto> StaffLookupAsync(
        int userId, int role, string type, int? id,
        ChatbotMessageRequestDto input, CancellationToken ct)
    {
        var admin = role == (int)RoleType.Admin;
        var management = role == (int)RoleType.Manager;
        var technician = role == (int)RoleType.Technician;
        var partner = management && await db.ManagerProfile.AnyAsync(m => m.UserId == userId && m.IsPartner, ct);
        var assistantRole = admin ? "admin" : technician ? "technician" : partner ? "partner" : "manager";
        var allowed = technician
            ? new[] { "tasks", "assignments", "repairs", "schedules", "quotes", "warrantyRequests", "warrantySchedules", "shifts", "partnerRequests", "repairItems", "repairParts" }
            : new[] { "tasks", "repairs", "schedules", "quotes", "invoices", "warranties", "warrantyRequests", "warrantySchedules", "shops", "revenue", "settlements", "partnerRequests", "complaints", "proposals", "shifts", "availableTechnicians", "travelFees", "platformFee", "policies", "activity" };
        if ((!admin && !management && !technician) || !allowed.Contains(type))
            throw new ArgumentException("Vai trò hiện tại không hỗ trợ loại tra cứu này.");
        if (type == "partnerRequests" && management && !partner)
            throw new ArgumentException("Hồ sơ đối tác dành cho chủ cửa hàng.");
        if (type == "activity" && !admin)
            throw new ArgumentException("Nhật ký hoạt động chỉ dành cho Admin.");
        if (type == "shifts" && admin)
            throw new ArgumentException("Admin không có chức năng xem ca làm việc trong trợ lý.");
        if (id.HasValue && (type is "tasks" or "revenue" or "availableTechnicians" or "activity"))
            throw new ArgumentException("Loại tổng hợp này không sử dụng lookupId; hãy dùng shopId nếu cần.");
        if ((input.From.HasValue || input.To.HasValue) && type is not ("revenue" or "availableTechnicians"))
            throw new ArgumentException("Khoảng thời gian chỉ dùng cho doanh thu hoặc tìm kỹ thuật viên trống lịch.");

        var members = ManagementMemberships(userId, partner);
        var techId = technician ? await db.TechnicianProfile.AsNoTracking().Where(t => t.UserId == userId)
            .Select(t => (int?)t.TechnicianId).SingleOrDefaultAsync(ct) : null;
        if (technician && !techId.HasValue)
            throw new KeyNotFoundException("Không tìm thấy hồ sơ kỹ thuật viên.");
        var techShops = TechnicianMemberships(techId);
        var shopId = input.ShopId;
        var shopQuery = ShopScope(role, members, techShops).Where(s => !shopId.HasValue || s.ShopId == shopId.Value);
        if (shopId.HasValue && !await shopQuery.AnyAsync(ct))
            throw new KeyNotFoundException("Không tìm thấy cửa hàng trong phạm vi quyền.");

        // Không đọc đơn của cửa hàng trước thời điểm tham gia hoặc đơn đã bị thu hồi phân công.
        var repairs = db.RepairRequest.AsNoTracking().Where(r => shopQuery.Any(s => s.ShopId == r.ShopId) &&
            (admin || (management && members.Any(m => m.ShopId == r.ShopId && r.CreatedAt >= m.JoinedAt)) ||
             (technician && r.RepairAssignment.Any(a => a.TechnicianId == techId && a.AssignmentStatus == (int)RepairAssignmentStatus.Accepted))));
        var quotes = db.Quote.AsNoTracking().Where(q => repairs.Any(r => r.RepairRequestId == q.RepairRequestId) &&
            (!technician || q.TechnicianId == techId));
        var invoices = db.Invoice.AsNoTracking().Where(i => shopQuery.Any(s => s.ShopId == i.ShopId) &&
            (admin || members.Any(m => m.ShopId == i.ShopId && i.IssuedAt >= m.JoinedAt)));
        // Bảo hành thuộc cửa hàng hiện tại; KTV chỉ xem hồ sơ đang được giao, không cần là KTV đơn gốc.
        var claims = db.WarrantyRequest.AsNoTracking().Where(w => shopQuery.Any(s => s.ShopId == w.Warranty.RepairRequest.ShopId) &&
            (admin || (management && members.Any(m => m.ShopId == w.Warranty.RepairRequest.ShopId && w.CreatedAt >= m.JoinedAt)) ||
             (technician && w.TechnicianId == techId)));
        // Hồ sơ chuyển nhượng có thể được mời theo email trước khi gắn RecipientUserId.
        // Chỉ dùng email của tài khoản hiện tại để so khớp, không trả email ra chatbot.
        var accountEmail = partner
            ? await db.User.AsNoTracking().Where(u => u.UserId == userId)
                .Select(u => u.Email).SingleAsync(ct)
            : null;
        var partnerRequests = db.PartnerRequests.AsNoTracking().Where(r =>
            (admin || r.SubmittedByUserId == userId || r.RecipientUserId == userId ||
             (partner && r.RecipientUserId == null && r.RecipientEmail != null && r.RecipientEmail == accountEmail)) &&
            (!shopId.HasValue || r.ShopId == shopId.Value));
        var now = DateTime.UtcNow;
        var today = DateOnly.FromDateTime(now.AddHours(7));
        var result = new ChatbotMessageResponseDto
        {
            Source = "data",
            LookupType = type,
            LookupId = id,
            LookupAsOfUtc = now,
            AssistantRole = assistantRole
        };
        List<ChatbotRecordDto> rows;
        string label;
        switch (type)
        {
            case "repairs":
                label = "yêu cầu sửa chữa";
                result.ListWebPath = "/Records/Index";
                rows = await repairs.Where(r => !id.HasValue || r.RepairRequestId == id.Value)
                    .OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.RepairRequestId).Take(PageSize + 1)
                    .Select(r => new ChatbotRecordDto
                    {
                        Id = r.RepairRequestId,
                        RepairRequestId = r.RepairRequestId,
                        ShopId = r.ShopId,
                        ShopName = r.Shop.ShopName,
                        Status = r.Status,
                        CreatedAt = r.CreatedAt
                    }).ToListAsync(ct);
                break;
            case "schedules":
                label = "lịch sửa chữa";
                result.ListWebPath = "/ScheduleWeb/Index";
                rows = await db.RepairSchedule.AsNoTracking().Where(s => repairs.Any(r => r.RepairRequestId == s.RepairRequestId) &&
                    (!technician || (s.TechnicianId == techId && s.CustomerConfirmedAt != null)) &&
                    (id.HasValue ? s.RepairScheduleId == id.Value : s.IsCurrent && s.Status == (int)RepairScheduleStatus.Scheduled && s.EndTime > now))
                    .OrderBy(s => s.StartTime).ThenBy(s => s.RepairScheduleId).Take(PageSize + 1)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.RepairScheduleId,
                        RepairRequestId = s.RepairRequestId,
                        ShopName = s.RepairRequest.Shop.ShopName,
                        Status = s.Status,
                        StartTime = s.StartTime,
                        EndTime = s.EndTime,
                        ConfirmedAt = s.CustomerConfirmedAt
                    }).ToListAsync(ct);
                break;
            case "quotes":
                label = "báo giá";
                result.ListWebPath = "/Records/Quotes";
                rows = await quotes.Where(q => !id.HasValue || q.QuoteId == id.Value).OrderByDescending(q => q.CreatedAt)
                    .ThenByDescending(q => q.QuoteId).Take(PageSize + 1)
                    .Select(q => new ChatbotRecordDto
                    {
                        Id = q.QuoteId,
                        RepairRequestId = q.RepairRequestId,
                        Title = q.QuoteNumber,
                        ShopName = q.RepairRequest.Shop.ShopName,
                        Status = q.Status,
                        Amount = q.TotalAmount + (q.IsSupplemental ? 0m : q.RepairRequest.TravelFee + q.RepairRequest.PlatformFee),
                        CreatedAt = q.CreatedAt,
                        ValidUntil = q.ValidUntil
                    }).ToListAsync(ct);
                break;
            case "invoices":
                label = "hóa đơn";
                result.ListWebPath = "/Ledger/Index?kind=invoices";
                rows = await invoices.Where(i => !id.HasValue || i.InvoiceId == id.Value).OrderByDescending(i => i.IssuedAt)
                    .ThenByDescending(i => i.InvoiceId).Take(PageSize + 1)
                    .Select(i => new ChatbotRecordDto
                    {
                        Id = i.InvoiceId,
                        RepairRequestId = i.RepairRequestId,
                        Title = i.InvoiceNumber,
                        ShopName = i.Shop.ShopName,
                        Status = i.Status,
                        Amount = i.TotalAmount,
                        TravelFee = i.TravelFee,
                        PlatformFee = i.PlatformFee,
                        CreatedAt = i.IssuedAt
                    }).ToListAsync(ct);
                break;
            case "warranties":
                label = "phiếu bảo hành";
                result.ListWebPath = "/WarrantyWeb/Index";
                rows = await db.Warranty.AsNoTracking().Where(w => repairs.Any(r => r.RepairRequestId == w.RepairRequestId) &&
                    (!id.HasValue || w.WarrantyId == id.Value)).OrderByDescending(w => w.CreatedAt).ThenByDescending(w => w.WarrantyId).Take(PageSize + 1)
                    .Select(w => new ChatbotRecordDto
                    {
                        Id = w.WarrantyId,
                        RepairRequestId = w.RepairRequestId,
                        Title = w.WarrantyCode,
                        ShopName = w.RepairRequest.Shop.ShopName,
                        Status = w.Status,
                        WarrantyStartDate = w.StartDate,
                        WarrantyEndDate = w.EndDate,
                        IsActive = w.Status == 1 && w.StartDate <= today && w.EndDate >= today
                    }).ToListAsync(ct);
                break;
            case "warrantyRequests":
                label = "yêu cầu bảo hành";
                result.ListWebPath = "/WarrantyWeb/Requests";
                rows = await claims.Where(w => !id.HasValue || w.WarrantyRequestId == id.Value).OrderByDescending(w => w.CreatedAt)
                    .ThenByDescending(w => w.WarrantyRequestId).Take(PageSize + 1)
                    .Select(w => new ChatbotRecordDto
                    {
                        Id = w.WarrantyRequestId,
                        RepairRequestId = w.Warranty.RepairRequestId,
                        ShopName = w.Warranty.RepairRequest.Shop.ShopName,
                        Status = w.Status,
                        CreatedAt = w.CreatedAt
                    }).ToListAsync(ct);
                break;
            case "warrantySchedules":
                label = "lịch bảo hành";
                result.ListWebPath = "/ScheduleWeb/Index";
                rows = await db.WarrantySchedule.AsNoTracking().Where(s => claims.Any(w => w.WarrantyRequestId == s.WarrantyRequestId) &&
                    (!technician || (s.TechnicianId == techId && s.CustomerConfirmedAt != null)) &&
                    (id.HasValue ? s.WarrantyScheduleId == id.Value : s.IsCurrent && s.CancelledAt == null && s.CompletedAt == null && s.EndTime > now))
                    .OrderBy(s => s.StartTime).ThenBy(s => s.WarrantyScheduleId).Take(PageSize + 1)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.WarrantyScheduleId,
                        WarrantyRequestId = s.WarrantyRequestId,
                        RepairRequestId = s.WarrantyRequest.Warranty.RepairRequestId,
                        ShopName = s.WarrantyRequest.Warranty.RepairRequest.Shop.ShopName,
                        Status = s.CancelledAt != null ? 4 : s.CompletedAt != null ? 3 : s.IsCurrent ? 1 : 2,
                        StartTime = s.StartTime,
                        EndTime = s.EndTime,
                        ConfirmedAt = s.CustomerConfirmedAt
                    }).ToListAsync(ct);
                break;
            case "assignments":
                label = "phân công của bạn";
                result.ListWebPath = "/Records/Index";
                rows = await db.RepairAssignment.AsNoTracking().Where(a => a.TechnicianId == techId &&
                    shopQuery.Any(s => s.ShopId == a.RepairRequest.ShopId) && (a.AssignmentStatus == (int)RepairAssignmentStatus.Offered || a.AssignmentStatus == (int)RepairAssignmentStatus.Accepted) &&
                    (!id.HasValue || a.RepairAssignmentId == id.Value)).OrderByDescending(a => a.AssignedAt).ThenByDescending(a => a.RepairAssignmentId).Take(PageSize + 1)
                    .Select(a => new ChatbotRecordDto
                    {
                        Id = a.RepairAssignmentId,
                        RepairRequestId = a.RepairRequestId,
                        ShopName = a.RepairRequest.Shop.ShopName,
                        Status = a.AssignmentStatus,
                        CreatedAt = a.AssignedAt
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.Title = $"Phân công #{r.Id}";
                    r.StatusLabel = r.Status == 1 ? "Chờ nhận việc" : "Đã nhận việc";
                    r.Target = "repairRequest";
                    r.TargetId = r.RepairRequestId;
                    r.WebPath = $"/Records/Detail/{r.RepairRequestId}";
                }
                break;
            case "tasks":
                // Tổng hợp số lượng thực tế, không suy ra từ 5 bản ghi đầu.
                label = "nhóm công việc";
                rows = new List<ChatbotRecordDto>();
                rows.Add(Counter("Đơn sửa chữa đang xử lý", await repairs.CountAsync(r => r.Status != (int)RepairRequestStatus.Rejected && r.Status != (int)RepairRequestStatus.Paid && r.Status != (int)RepairRequestStatus.Cancelled, ct), "/Records/Index", "repairs"));
                if (!technician)
                {
                    rows.Add(Counter("Yêu cầu chờ tiếp nhận", await repairs.CountAsync(r => r.Status == (int)RepairRequestStatus.Pending, ct), "/Records/Index?status=1", "repairs"));
                    rows.Add(Counter("Báo giá nháp", await quotes.CountAsync(q => q.Status == (int)QuoteStatus.Draft, ct), "/Records/Quotes?status=1", "quotes"));
                    rows.Add(Counter("Hóa đơn chưa thanh toán", await invoices.CountAsync(i => i.Status == 1, ct), "/Ledger/Index?kind=invoices", "invoices"));
                }
                else
                {
                    rows.Add(Counter("Phân công chờ nhận", await db.RepairAssignment.CountAsync(a => a.TechnicianId == techId && a.AssignmentStatus == (int)RepairAssignmentStatus.Offered && shopQuery.Any(s => s.ShopId == a.RepairRequest.ShopId), ct), "/Records/Index", "assignments"));
                }
                rows.Add(Counter("Yêu cầu bảo hành đang mở", await claims.CountAsync(w => w.Status >= (int)WarrantyRequestStatus.Open && w.Status <= (int)WarrantyRequestStatus.TechnicianCompleted, ct), "/WarrantyWeb/Requests", "warrantyRequests"));
                if (!technician)
                {
                    rows.Add(Counter("Khiếu nại đang mở", await db.Complaints.CountAsync(c => c.IsOpen && repairs.Any(r => r.RepairRequestId == c.RepairRequestId), ct), "/V8/Index/complaints", "complaints"));
                    rows.Add(Counter("Đề xuất danh mục chờ duyệt", await db.CatalogProposals.CountAsync(c => c.State == 1 && shopQuery.Any(s => s.ShopId == c.ShopId) && (admin || members.Any(m => m.ShopId == c.ShopId && c.CreatedAt >= m.JoinedAt)), ct), "/V8/Index/proposals", "proposals"));
                }
                if (admin || partner)
                {
                    rows.Add(Counter("Hồ sơ đang chờ Admin", await partnerRequests.CountAsync(r => r.State == RequestState.PendingAdmin, ct), "/Workflow/Index?section=history", "partnerRequests"));
                }
                break;
            case "activity":
                if (shopId.HasValue) throw new ArgumentException("Nhật ký toàn hệ thống không lọc theo shopId.");
                label = "thống kê hoạt động API trong 24 giờ gần nhất";
                result.ListWebPath = "/V8/Index/activity";
                var recent = db.ActivityLogs.AsNoTracking().Where(a => a.CreatedAt >= now.AddHours(-24));
                rows = new List<ChatbotRecordDto>
                {
                    Counter("Lượt ghi nhật ký", await recent.CountAsync(ct), result.ListWebPath, "activity"),
                    Counter("Lượt trả mã 4xx", await recent.CountAsync(a => a.StatusCode >= 400 && a.StatusCode < 500, ct), result.ListWebPath, "activity"),
                    Counter("Lượt trả mã 5xx", await recent.CountAsync(a => a.StatusCode >= 500, ct), result.ListWebPath, "activity")
                };
                break;
            case "revenue":
                label = "cửa hàng có doanh thu";
                result.ListWebPath = "/V8/Index/revenue";
                var (start, end) = Period(input, now, false);
                result.FromUtc = start;
                result.ToUtc = end;
                var payments = db.Payment.AsNoTracking().Where(p => p.Status == 2 && p.PaidAt >= start && p.PaidAt < end &&
                    invoices.Any(i => i.InvoiceId == p.InvoiceId) && (admin || members.Any(m => m.ShopId == p.Invoice.ShopId && p.PaidAt >= m.JoinedAt)));
                result.TotalAmount = await payments.SumAsync(p => (decimal?)p.Amount, ct) ?? 0m;
                result.TotalCount = await payments.CountAsync(ct);
                rows = await payments.GroupBy(p => new { p.Invoice.ShopId, p.Invoice.Shop.ShopName })
                    .Select(g => new ChatbotRecordDto
                    {
                        Id = g.Key.ShopId,
                        ShopId = g.Key.ShopId,
                        ShopName = g.Key.ShopName,
                        Amount = g.Sum(p => p.Amount),
                        Count = g.Count()
                    }).OrderByDescending(r => r.Amount).ThenBy(r => r.Id).Take(PageSize + 1).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.Title = r.ShopName;
                    r.StatusLabel = "Tiền đã nhận, chưa trừ chi phí";
                    r.Target = "revenue";
                    r.TargetId = r.Id;
                    r.WebPath = $"/V8/Index/revenue?shopId={r.Id}";
                }
                break;
            case "settlements":
                label = "hóa đơn chưa đối soát";
                result.ListWebPath = "/V8/Index/settlements";
                var unsettled = invoices.Where(i => i.Status == 2 && i.PaidAt != null && i.PlatformFee > 0 &&
                    db.Payment.Any(p => p.InvoiceId == i.InvoiceId && p.Status == 2) &&
                    !db.PlatformFeeSettlements.Any(s => s.InvoiceId == i.InvoiceId) && (!id.HasValue || i.InvoiceId == id.Value));
                result.TotalAmount = await unsettled.SumAsync(i => (decimal?)i.PlatformFee, ct) ?? 0m;
                result.TotalCount = await unsettled.CountAsync(ct);
                rows = await unsettled.OrderByDescending(i => i.IssuedAt).ThenByDescending(i => i.InvoiceId).Take(PageSize + 1)
                    .Select(i => new ChatbotRecordDto
                    {
                        Id = i.InvoiceId,
                        Title = i.InvoiceNumber,
                        ShopName = i.Shop.ShopName,
                        Amount = i.PlatformFee
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.StatusLabel = "Phí chưa đối soát";
                    r.Target = "invoice";
                    r.TargetId = r.Id;
                    r.WebPath = $"/Ledger/Detail/{r.Id}?kind=invoices";
                }
                break;
            case "partnerRequests":
                label = "hồ sơ đối tác";
                result.ListWebPath = "/Workflow/Index?section=history";
                // Giữ quyền người gửi/nhận, không mở tài liệu xác minh cho thành viên shop khác.
                rows = await partnerRequests.Where(r => !id.HasValue || r.PartnerRequestId == id.Value)
                    .OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.PartnerRequestId).Take(PageSize + 1)
                    .Select(r => new ChatbotRecordDto
                    {
                        Id = r.PartnerRequestId,
                        ShopId = r.ShopId,
                        Status = (int)r.State,
                        CreatedAt = r.CreatedAt,
                        Title = r.Kind == RequestKind.ShopVerification ? "Xác minh cửa hàng" : r.Kind == RequestKind.TechnicianVerification ? "Xác minh kỹ thuật viên" : r.Kind == RequestKind.Transfer ? "Chuyển nhượng" : r.Kind == RequestKind.TechnicianSpecialization ? "Cập nhật chuyên môn" : "Đóng cửa hàng"
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.StatusLabel = r.Status switch { 1 => "Nháp", 2 => "Chờ người nhận", 3 => "Chờ quản trị viên", 4 => "Cần bổ sung", 5 => "Hoàn tất", 6 => "Từ chối", 7 => "Đã hủy", _ => "Khác" };
                    r.Target = "partnerRequest";
                    r.TargetId = r.Id;
                    r.WebPath = $"/Workflow/Index?section=history&recordId={r.Id}";
                }
                break;
            case "complaints":
                label = "khiếu nại";
                result.ListWebPath = "/V8/Index/complaints";
                rows = await db.Complaints.AsNoTracking().Where(c => repairs.Any(r => r.RepairRequestId == c.RepairRequestId) && (!id.HasValue || c.Id == id.Value))
                    .OrderByDescending(c => c.CreatedAt).ThenByDescending(c => c.Id).Take(PageSize + 1)
                    .Select(c => new ChatbotRecordDto
                    {
                        Id = c.Id,
                        RepairRequestId = c.RepairRequestId,
                        Title = "Khiếu nại",
                        Status = c.State,
                        CreatedAt = c.CreatedAt
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.StatusLabel = r.Status switch { 1 => "Mới", 2 => "Đang xử lý", 3 => "Đã giải quyết", 4 => "Từ chối", _ => "Khác" };
                    r.Target = "complaint";
                    r.TargetId = r.Id;
                    r.WebPath = $"/V8/Index/complaints?recordId={r.Id}";
                }
                break;
            case "proposals":
                label = "đề xuất danh mục";
                result.ListWebPath = "/V8/Index/proposals";
                rows = await db.CatalogProposals.AsNoTracking().Where(c => shopQuery.Any(s => s.ShopId == c.ShopId) &&
                    (admin || members.Any(m => m.ShopId == c.ShopId && c.CreatedAt >= m.JoinedAt)) && (!id.HasValue || c.Id == id.Value))
                    .OrderByDescending(c => c.CreatedAt).ThenByDescending(c => c.Id).Take(PageSize + 1)
                    .Select(c => new ChatbotRecordDto
                    {
                        Id = c.Id,
                        Title = c.Name,
                        Status = c.State,
                        CreatedAt = c.CreatedAt,
                        Amount = c.SuggestedPrice
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.StatusLabel = r.Status switch { 1 => "Chờ duyệt", 2 => "Cần bổ sung", 3 => "Đã duyệt", 4 => "Từ chối", 5 => "Đã hủy", _ => "Khác" };
                    r.Target = "catalogProposal";
                    r.TargetId = r.Id;
                    r.WebPath = $"/V8/Index/proposals?recordId={r.Id}";
                }
                break;
            case "shifts":
                label = "ca làm việc";
                result.ListWebPath = "/V8/Index/shifts";
                rows = await db.WorkShifts.AsNoTracking().Where(w => shopQuery.Any(s => s.ShopId == w.ShopId) &&
                    (!technician || w.TechnicianId == techId) && (id.HasValue ? w.Id == id.Value : !w.IsCancelled && w.EndUtc > now))
                    .OrderBy(w => w.StartUtc).ThenBy(w => w.Id).Take(PageSize + 1)
                    .Select(w => new ChatbotRecordDto
                    {
                        Id = w.Id,
                        ShopId = w.ShopId,
                        Title = "Ca làm việc",
                        StatusLabel = w.IsCancelled ? "Đã hủy" : "Đã xếp ca",
                        StartTime = w.StartUtc,
                        EndTime = w.EndUtc
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.Target = "workShift";
                    r.TargetId = r.Id;
                    r.WebPath = "/V8/Index/shifts";
                }
                break;
            case "availableTechnicians":
                if (!shopId.HasValue) throw new ArgumentException("Hãy chọn shopId để tìm kỹ thuật viên trống lịch.");
                label = "kỹ thuật viên có ca phù hợp và chưa có lịch trùng";
                var (slotStart, slotEnd) = Period(input, now, true);
                result.FromUtc = slotStart;
                result.ToUtc = slotEnd;
                rows = await db.TechnicianShop.AsNoTracking().Where(t => t.ShopId == shopId.Value && shopQuery.Any(s => s.ShopId == t.ShopId) &&
                    t.LeftAt == null && t.Status == TechnicianShopStatus.Active &&
                    t.Technician.IsVerified && t.Technician.User.Status == 1 && t.Shop.IsVerified && t.Shop.Status == (int)ShopStatus.Active &&
                    db.WorkShifts.Any(w => w.ShopId == t.ShopId && w.TechnicianId == t.TechnicianId && !w.IsCancelled && w.StartUtc <= slotStart && w.EndUtc >= slotEnd) &&
                    !db.RepairSchedule.Any(s => s.TechnicianId == t.TechnicianId && s.IsCurrent && s.Status == (int)RepairScheduleStatus.Scheduled && s.StartTime < slotEnd && s.EndTime > slotStart) &&
                    !db.WarrantySchedule.Any(s => s.TechnicianId == t.TechnicianId && s.IsCurrent && s.CancelledAt == null && s.CompletedAt == null && s.StartTime < slotEnd && s.EndTime > slotStart))
                    .OrderBy(t => t.TechnicianId).Take(PageSize + 1)
                    .Select(t => new ChatbotRecordDto
                    {
                        Id = t.TechnicianId,
                        ShopId = t.ShopId,
                        Title = t.Technician.User.FullName,
                        StatusLabel = "Có ca và không trùng lịch; cần kiểm tra chuyên môn trước khi phân công"
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.Target = "technician";
                    r.TargetId = r.Id;
                }
                break;
            case "shops":
            case "travelFees":
                label = type == "shops" ? "cửa hàng" : "cấu hình phí di chuyển";
                rows = await shopQuery.Where(s => !id.HasValue || s.ShopId == id.Value).OrderBy(s => s.ShopId).Take(PageSize + 1)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.ShopId,
                        ShopId = s.ShopId,
                        Title = s.ShopName,
                        Status = s.Status,
                        Amount = type == "travelFees" ? s.TravelFee : null
                    }).ToListAsync(ct);
                foreach (var r in rows)
                {
                    r.StatusLabel = type == "travelFees" ? "Phí cố định khi sửa tại nhà" : r.Status switch { 1 => "Hoạt động", 2 => "Tạm ngừng", 3 => "Đình chỉ", 4 => "Chờ xác minh", 5 => "Đang đóng", 6 => "Đã đóng", _ => "Trạng thái khác" };
                    r.Target = type == "travelFees" ? "travelFee" : "shop";
                    r.TargetId = r.Id;
                    r.WebPath = type == "travelFees" && management ? $"/ShopSettings/Travel?shopId={r.Id}" : $"/ShopWeb/Detail/{r.Id}";
                }
                break;
            case "platformFee":
                label = "cấu hình phí nền tảng";
                var fee = await db.PlatformFeeSettings.AsNoTracking().Where(f => f.Id == 1).Select(f => (decimal?)f.Amount).SingleOrDefaultAsync(ct) ?? 0m;
                rows = id.HasValue && id.Value != 1 ? new() : new() { new ChatbotRecordDto
                {
                    Id = 1,
                    Title = "Phí nền tảng",
                    Amount = fee,
                    StatusLabel = "Mức phí hiện hành toàn hệ thống",
                    Target = "platformFee",
                    TargetId = 1,
                    WebPath = admin ? "/ShopSettings/Platform" : string.Empty
                } };
                break;
            case "policies":
                label = "chính sách bảo hành (dịch vụ, hạng mục, linh kiện)";
                result.ListWebPath = "/WarrantyWeb/Policies";
                if (id.HasValue) throw new ArgumentException("Hãy lọc chính sách bằng shopId; lookupId không áp dụng.");
                // Lấy các chính sách đang áp dụng, dùng chung DTO hiển thị.
                var servicePolicies = db.ShopService.AsNoTracking().Where(s => shopQuery.Any(x => x.ShopId == s.ShopId) && s.IsActive)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.ShopServiceId,
                        ShopId = s.ShopId,
                        ShopName = s.Shop.ShopName,
                        Title = s.Service.ServiceName,
                        WarrantyDays = s.WarrantyDays,
                        Terms = s.WarrantyTerms,
                        Target = "servicePolicy"
                    });
                var itemPolicies = db.ShopRepairItem.AsNoTracking().Where(s => shopQuery.Any(x => x.ShopId == s.ShopId) && s.IsActive)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.ShopRepairItemId,
                        ShopId = s.ShopId,
                        ShopName = s.Shop.ShopName,
                        Title = s.RepairItem.ItemName,
                        WarrantyDays = s.WarrantyDays,
                        Terms = s.WarrantyTerms,
                        Target = "itemPolicy"
                    });
                var partPolicies = db.ShopRepairPart.AsNoTracking().Where(s => shopQuery.Any(x => x.ShopId == s.ShopId) && s.IsActive)
                    .Select(s => new ChatbotRecordDto
                    {
                        Id = s.ShopRepairPartId,
                        ShopId = s.ShopId,
                        ShopName = s.Shop.ShopName,
                        Title = s.RepairPart.PartName,
                        WarrantyDays = s.WarrantyDays,
                        Terms = s.WarrantyTerms,
                        Target = "partPolicy"
                    });
                // Mỗi nhóm được giới hạn ở SQL, sau đó ghép để tránh tải toàn bộ danh mục.
                rows = await servicePolicies.OrderBy(s => s.Id).Take(PageSize + 1).ToListAsync(ct);
                rows.AddRange(await itemPolicies.OrderBy(s => s.Id).Take(PageSize + 1).ToListAsync(ct));
                rows.AddRange(await partPolicies.OrderBy(s => s.Id).Take(PageSize + 1).ToListAsync(ct));
                foreach (var r in rows)
                {
                    r.StatusLabel = $"Bảo hành {r.WarrantyDays} ngày";
                    r.TargetId = r.Id;
                    r.WebPath = "/WarrantyWeb/Policies";
                }
                break;
            case "repairItems":
                label = "hạng mục sửa chữa trong danh mục";
                rows = await db.RepairItem.AsNoTracking().Where(i => i.IsActive && (!id.HasValue || i.RepairItemId == id.Value) &&
                    (!shopId.HasValue || db.ShopRepairItem.Any(s => s.ShopId == shopId.Value && s.RepairItemId == i.RepairItemId && s.IsActive)))
                    .OrderBy(i => i.RepairItemId).Take(PageSize + 1).Select(i => new ChatbotRecordDto
                    {
                        Id = i.RepairItemId,
                        Title = i.ItemName,
                        StatusLabel = "Danh mục tham khảo",
                        Target = "repairItem",
                        TargetId = i.RepairItemId
                    }).ToListAsync(ct);
                break;
            case "repairParts":
                label = "linh kiện trong danh mục";
                rows = await db.RepairPart.AsNoTracking().Where(i => i.IsActive && (!id.HasValue || i.RepairPartId == id.Value) &&
                    (!shopId.HasValue || db.ShopRepairPart.Any(s => s.ShopId == shopId.Value && s.RepairPartId == i.RepairPartId && s.IsActive)))
                    .OrderBy(i => i.RepairPartId).Take(PageSize + 1).Select(i => new ChatbotRecordDto
                    {
                        Id = i.RepairPartId,
                        Title = i.PartName,
                        StatusLabel = "Danh mục tham khảo",
                        Target = "repairPart",
                        TargetId = i.RepairPartId
                    }).ToListAsync(ct);
                break;
            default:
                throw new ArgumentException("Loại tra cứu không hợp lệ.");
        }

        var summary = type is "tasks" or "activity";
        result.HasMore = !summary && rows.Count > PageSize;
        result.Records = summary ? rows : rows.Take(PageSize).ToList();
        foreach (var r in result.Records)
        {
            r.CreatedAt = AsUtc(r.CreatedAt);
            r.StartTime = AsUtc(r.StartTime);
            r.EndTime = AsUtc(r.EndTime);
            r.ConfirmedAt = AsUtc(r.ConfirmedAt);
            r.ValidUntil = AsUtc(r.ValidUntil);
            if (type is "repairs" or "schedules" or "quotes" or "invoices" or "warranties" or "warrantyRequests" or "warrantySchedules")
                SetNavigation(r, type);
        }
        result.Reply = result.Records.Count == 0 ? $"Không tìm thấy {label} trong phạm vi quyền." :
            $"Tìm thấy {result.Records.Count} {label}{(result.HasMore ? " (còn dữ liệu khác)" : "")}.\n" +
            string.Join("\n", result.Records.Select(r => r.Count.HasValue && !r.Amount.HasValue ? $"- {r.Title}: {r.Count}." : Summarize(r)));
        if (result.TotalAmount.HasValue)
            result.Reply += $"\nTổng toàn bộ phạm vi: {result.TotalAmount.Value.ToString("N0", CultureInfo.GetCultureInfo("vi-VN"))} đ ({result.TotalCount} bản ghi).";
        if (type == "revenue")
            result.Reply += " Đây là tiền đã nhận, không phải lợi nhuận.";
        if (result.FromUtc.HasValue && result.ToUtc.HasValue)
            result.Reply += $"\nKhoảng thời gian: {result.FromUtc.Value.AddHours(7):dd/MM/yyyy HH:mm} – {result.ToUtc.Value.AddHours(7):dd/MM/yyyy HH:mm} (giờ VN, không gồm mốc cuối).";
        if (type == "availableTechnicians")
            result.Reply += " Đây là kết quả kiểm tra ca/lịch, không bảo đảm kỹ thuật viên có thể nhận việc.";
        return result;
    }

    private static ChatbotRecordDto Counter(string title, int count, string path, string target) => new()
    {
        Title = title,
        Count = count,
        StatusLabel = $"{count} bản ghi",
        WebPath = path,
        Target = target
    };

    // Doanh thu mặc định tháng hiện tại theo giờ VN; lịch trống phải có khoảng giờ cụ thể.
    private static (DateTime Start, DateTime End) Period(ChatbotMessageRequestDto input, DateTime now, bool slot)
    {
        var local = now.AddHours(7);
        var month = new DateTime(local.Year, local.Month, 1, 0, 0, 0, DateTimeKind.Utc).AddHours(-7);
        if (input.From.HasValue != input.To.HasValue || (slot && !input.From.HasValue))
            throw new ArgumentException("Hãy cung cấp cả from và to (ISO 8601 có múi giờ).");
        var start = input.From?.UtcDateTime ?? month;
        var end = input.To?.UtcDateTime ?? month.AddHours(7).AddMonths(1).AddHours(-7);
        // Nếu không chọn khoảng ngày, hiểu các mốc tiếng Việt phổ biến; mặc định tháng này.
        if (!slot && !input.From.HasValue)
        {
            var text = ChatbotLookupIntent.Normalize(input.Message);
            var localDay = DateTime.SpecifyKind(local.Date, DateTimeKind.Utc).AddHours(-7);
            var week = localDay.AddDays(-((int)local.DayOfWeek + 6) % 7);
            if (text.Contains("hom qua")) (start, end) = (localDay.AddDays(-1), localDay);
            else if (text.Contains("hom nay")) (start, end) = (localDay, localDay.AddDays(1));
            else if (text.Contains("thang truoc")) (start, end) = (month.AddHours(7).AddMonths(-1).AddHours(-7), month);
            else if (text.Contains("tuan truoc")) (start, end) = (week.AddDays(-7), week);
            else if (text.Contains("tuan nay")) (start, end) = (week, week.AddDays(7));
        }
        if (end <= start || end - start > TimeSpan.FromDays(slot ? 1 : 366) || (slot && start < now))
            throw new ArgumentException("Khoảng thời gian không hợp lệ hoặc vượt giới hạn.");
        return (start, end);
    }
}
