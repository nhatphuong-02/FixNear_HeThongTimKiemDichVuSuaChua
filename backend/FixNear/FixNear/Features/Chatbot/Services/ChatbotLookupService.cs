using System.Globalization;
using FixNear.Domain.Enums;
using FixNear.Features.Chatbot.DTOs;
using FixNear.Features.Chatbot.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Chatbot.Services;

// Công cụ chỉ đọc. Mọi truy vấn bắt đầu từ chủ sở hữu thực tế lấy theo JWT.
// Không nhận CustomerId, UserId, tên bảng hoặc câu lệnh SQL từ Gemini/client.
public sealed partial class ChatbotLookupService : IChatbotLookupService
{
    private readonly FixNearDbContext db;

    public ChatbotLookupService(FixNearDbContext db)
    {
        this.db = db;
    }

    private const int PageSize = 5;

    public async Task<ChatbotMessageResponseDto> LookupAsync(
        int userId, string lookupType, int? lookupId, ChatbotMessageRequestDto input, CancellationToken ct)
    {
        var role = await db.User.AsNoTracking()
            .Where(u => u.UserId == userId && u.Status == (int)UserStatus.Active)
            .Select(u => (int?)u.RoleType).SingleOrDefaultAsync(ct);
        if (!role.HasValue)
            throw new KeyNotFoundException("Không tìm thấy tài khoản đang hoạt động.");
        if (role != (int)RoleType.Customer)
            return await StaffLookupAsync(userId, role.Value, lookupType, lookupId, input, ct);
        if (input.ShopId.HasValue || input.From.HasValue || input.To.HasValue)
            throw new ArgumentException("Bộ lọc này chỉ áp dụng cho trợ lý vận hành.");
        var customerId = await db.CustomerProfile.AsNoTracking()
            .Where(c => c.UserId == userId && c.User.Status == (int)UserStatus.Active && c.User.RoleType == (int)RoleType.Customer)
            .Select(c => (int?)c.CustomerId)
            .SingleOrDefaultAsync(ct);

        if (!customerId.HasValue)
            throw new KeyNotFoundException("Không tìm thấy hồ sơ khách hàng.");

        var cid = customerId.Value;
        var now = DateTime.UtcNow;
        var today = DateOnly.FromDateTime(now.AddHours(7));
        List<ChatbotRecordDto> rows;
        string title;
        string listPath;

        switch (lookupType)
        {
            case "repairs":
                title = "yêu cầu sửa chữa";
                listPath = "/Records/Index";
                rows = await Repairs(cid, lookupId, ct);
                break;
            case "schedules":
                title = "lịch sửa chữa";
                listPath = "/ScheduleWeb/Index";
                rows = await Schedules(cid, lookupId, now, ct);
                break;
            case "quotes":
                title = "báo giá";
                listPath = "/Records/Quotes";
                rows = await Quotes(cid, lookupId, ct);
                break;
            case "invoices":
                title = "hóa đơn";
                listPath = "/Ledger/Index?kind=invoices";
                rows = await Invoices(cid, lookupId, ct);
                break;
            case "warranties":
                title = "phiếu bảo hành";
                listPath = "/WarrantyWeb/Index";
                rows = await Warranties(cid, lookupId, today, ct);
                break;
            case "warrantyRequests":
                title = "yêu cầu bảo hành";
                listPath = "/WarrantyWeb/Requests";
                rows = await WarrantyRequests(cid, lookupId, ct);
                break;
            case "warrantySchedules":
                title = "lịch bảo hành";
                listPath = "/WarrantyWeb/Requests";
                rows = await WarrantySchedules(cid, lookupId, now, ct);
                break;
            default:
                throw new ArgumentException("Loại tra cứu không hợp lệ.");
        }

        var more = rows.Count > PageSize;
        rows = rows.Take(PageSize).ToList();
        foreach (var row in rows)
        {
            // SQL DATETIME2 lưu UTC nhưng EF có thể trả Kind=Unspecified.
            row.CreatedAt = AsUtc(row.CreatedAt);
            row.StartTime = AsUtc(row.StartTime);
            row.EndTime = AsUtc(row.EndTime);
            row.ConfirmedAt = AsUtc(row.ConfirmedAt);
            row.ValidUntil = AsUtc(row.ValidUntil);
            SetNavigation(row, lookupType);
            if (lookupType == "quotes" && row.Status == (int)QuoteStatus.Sent && row.ValidUntil.HasValue && row.ValidUntil.Value < now)
                row.StatusLabel = "Đã gửi, quá thời hạn phản hồi";
        }

        // Không phân biệt ID không tồn tại và ID thuộc người khác.
        // Không trả thông tin hồ sơ ngoài quyền, kể cả qua thông báo lỗi.
        var reply = rows.Count == 0
            ? (lookupId.HasValue ? "Không tìm thấy hồ sơ phù hợp trong tài khoản của bạn." : $"Bạn chưa có {title} phù hợp.")
            : $"Tìm thấy {rows.Count} {title}{(more ? " (còn hồ sơ khác)" : "")}. " +
              string.Join("\n", rows.Select(Summarize));

        return new ChatbotMessageResponseDto
        {
            Source = "data",
            Reply = reply,
            LookupType = lookupType,
            LookupId = lookupId,
            Records = rows,
            HasMore = more,
            ListWebPath = listPath,
            LookupAsOfUtc = now
        };
    }

    private Task<List<ChatbotRecordDto>> Repairs(int cid, int? id, CancellationToken ct) =>
        db.RepairRequest.AsNoTracking()
            .Where(r => r.CustomerId == cid && (!id.HasValue || r.RepairRequestId == id.Value))
            .OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.RepairRequestId)
            .Take(PageSize + 1)
            .Select(r => new ChatbotRecordDto
            {
                Id = r.RepairRequestId, RepairRequestId = r.RepairRequestId,
                ShopName = r.Shop.ShopName, Status = r.Status, CreatedAt = r.CreatedAt
            }).ToListAsync(ct);

    private Task<List<ChatbotRecordDto>> Schedules(int cid, int? id, DateTime now, CancellationToken ct) =>
        db.RepairSchedule.AsNoTracking()
            .Where(s => s.RepairRequest.CustomerId == cid &&
                (id.HasValue ? s.RepairScheduleId == id.Value :
                    s.IsCurrent && s.Status == (int)RepairScheduleStatus.Scheduled && s.EndTime > now))
            .OrderBy(s => s.StartTime).ThenBy(s => s.RepairScheduleId).Take(PageSize + 1)
            .Select(s => new ChatbotRecordDto
            {
                Id = s.RepairScheduleId, RepairRequestId = s.RepairRequestId,
                ShopName = s.RepairRequest.Shop.ShopName, Status = s.Status,
                StartTime = s.StartTime, EndTime = s.EndTime, ConfirmedAt = s.CustomerConfirmedAt
            }).ToListAsync(ct);

    // Không bao giờ hiển thị báo giá nháp; phụ phí chỉ cộng cho báo giá gốc.
    private Task<List<ChatbotRecordDto>> Quotes(int cid, int? id, CancellationToken ct) =>
        db.Quote.AsNoTracking()
            .Where(q => q.RepairRequest.CustomerId == cid && q.Status != (int)QuoteStatus.Draft &&
                (!id.HasValue || q.QuoteId == id.Value))
            .OrderByDescending(q => q.CreatedAt).ThenByDescending(q => q.QuoteId).Take(PageSize + 1)
            .Select(q => new ChatbotRecordDto
            {
                Id = q.QuoteId, RepairRequestId = q.RepairRequestId, Title = q.QuoteNumber,
                ShopName = q.RepairRequest.Shop.ShopName, Status = q.Status,
                Amount = q.TotalAmount + (q.IsSupplemental ? 0m : q.RepairRequest.TravelFee + q.RepairRequest.PlatformFee),
                TravelFee = q.IsSupplemental ? 0m : q.RepairRequest.TravelFee,
                PlatformFee = q.IsSupplemental ? 0m : q.RepairRequest.PlatformFee,
                CreatedAt = q.CreatedAt, ValidUntil = q.ValidUntil
            }).ToListAsync(ct);

    private Task<List<ChatbotRecordDto>> Invoices(int cid, int? id, CancellationToken ct) =>
        db.Invoice.AsNoTracking()
            .Where(i => i.CustomerId == cid && i.RepairRequest.CustomerId == cid && (!id.HasValue || i.InvoiceId == id.Value))
            .OrderByDescending(i => i.IssuedAt).ThenByDescending(i => i.InvoiceId).Take(PageSize + 1)
            .Select(i => new ChatbotRecordDto
            {
                Id = i.InvoiceId, RepairRequestId = i.RepairRequestId, Title = i.InvoiceNumber,
                ShopName = i.Shop.ShopName, Status = i.Status, Amount = i.TotalAmount,
                TravelFee = i.TravelFee, PlatformFee = i.PlatformFee, CreatedAt = i.IssuedAt
            }).ToListAsync(ct);

    // Hiệu lực tính theo ngày Việt Nam, thống nhất với WarrantyService.
    private Task<List<ChatbotRecordDto>> Warranties(int cid, int? id, DateOnly today, CancellationToken ct) =>
        db.Warranty.AsNoTracking()
            .Where(w => w.RepairRequest.CustomerId == cid && (!id.HasValue || w.WarrantyId == id.Value))
            .OrderByDescending(w => w.CreatedAt).ThenByDescending(w => w.WarrantyId).Take(PageSize + 1)
            .Select(w => new ChatbotRecordDto
            {
                Id = w.WarrantyId, RepairRequestId = w.RepairRequestId, Title = w.WarrantyCode,
                ShopName = w.RepairRequest.Shop.ShopName, Status = w.Status, CreatedAt = w.CreatedAt,
                WarrantyStartDate = w.StartDate, WarrantyEndDate = w.EndDate,
                IsActive = w.Status == 1 && w.StartDate <= today && w.EndDate >= today,
                Terms = w.Terms
            }).ToListAsync(ct);

    private Task<List<ChatbotRecordDto>> WarrantyRequests(int cid, int? id, CancellationToken ct) =>
        db.WarrantyRequest.AsNoTracking()
            .Where(r => r.CustomerId == cid && r.Warranty.RepairRequest.CustomerId == cid &&
                (!id.HasValue || r.WarrantyRequestId == id.Value))
            .OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.WarrantyRequestId).Take(PageSize + 1)
            .Select(r => new ChatbotRecordDto
            {
                Id = r.WarrantyRequestId, RepairRequestId = r.Warranty.RepairRequestId,
                ShopName = r.Warranty.RepairRequest.Shop.ShopName, Status = r.Status, CreatedAt = r.CreatedAt
            }).ToListAsync(ct);

    private Task<List<ChatbotRecordDto>> WarrantySchedules(int cid, int? id, DateTime now, CancellationToken ct) =>
        db.WarrantySchedule.AsNoTracking()
            .Where(s => s.WarrantyRequest.CustomerId == cid && s.WarrantyRequest.Warranty.RepairRequest.CustomerId == cid &&
                (id.HasValue ? s.WarrantyScheduleId == id.Value :
                    s.IsCurrent && s.CancelledAt == null && s.CompletedAt == null && s.EndTime > now &&
                    s.WarrantyRequest.Status >= 1 && s.WarrantyRequest.Status <= 4))
            .OrderBy(s => s.StartTime).ThenBy(s => s.WarrantyScheduleId).Take(PageSize + 1)
            .Select(s => new ChatbotRecordDto
            {
                Id = s.WarrantyScheduleId, RepairRequestId = s.WarrantyRequest.Warranty.RepairRequestId,
                WarrantyRequestId = s.WarrantyRequestId, ShopName = s.WarrantyRequest.Warranty.RepairRequest.Shop.ShopName,
                Status = s.CancelledAt != null ? 4 : s.CompletedAt != null ? 3 : s.IsCurrent ? 1 : 2,
                StartTime = s.StartTime, EndTime = s.EndTime, ConfirmedAt = s.CustomerConfirmedAt
            }).ToListAsync(ct);

    private static DateTime? AsUtc(DateTime? value) => value.HasValue
        ? DateTime.SpecifyKind(value.Value, DateTimeKind.Utc) : null;

    // Danh sách route cố định; không cho Gemini sinh URL hoặc thao tác ghi dữ liệu.
    private static void SetNavigation(ChatbotRecordDto r, string type)
    {
        r.TargetId = r.Id;
        switch (type)
        {
            case "repairs":
                r.Title = $"Yêu cầu sửa chữa #{r.Id}";
                r.StatusLabel = RepairLabel(r.Status);
                r.Target = "repairRequest";
                r.WebPath = $"/Records/Detail/{r.Id}";
                break;
            case "schedules":
                r.Title = $"Lịch sửa chữa #{r.Id}";
                r.StatusLabel = ScheduleLabel(r);
                r.Target = "repairRequest";
                r.TargetId = r.RepairRequestId;
                r.WebPath = $"/Records/Detail/{r.RepairRequestId}";
                break;
            case "quotes":
                r.StatusLabel = r.Status switch { 1 => "Báo giá nháp", 2 => "Đã gửi", 3 => "Đã chấp nhận", 4 => "Đã từ chối", _ => "Trạng thái khác" };
                r.Target = "quote";
                r.WebPath = $"/Records/QuoteDetail/{r.Id}";
                break;
            case "invoices":
                r.StatusLabel = r.Status switch { 1 => "Chưa thanh toán", 2 => "Đã thanh toán", 3 => "Đã hủy", _ => "Trạng thái khác" };
                r.Target = "invoice";
                r.WebPath = $"/Ledger/Detail/{r.Id}?kind=invoices";
                break;
            case "warranties":
                r.StatusLabel = r.IsActive == true ? "Còn hiệu lực" : "Không có hiệu lực hiện tại";
                r.Target = "warranty";
                r.WebPath = $"/WarrantyWeb/Detail/{r.Id}";
                break;
            case "warrantyRequests":
                r.Title = $"Yêu cầu bảo hành #{r.Id}";
                r.StatusLabel = r.Status switch { 1 => "Chờ tiếp nhận", 2 => "Đã phân công", 3 => "Đang bảo hành", 4 => "Đã hoàn thành kỹ thuật", 5 => "Đã nghiệm thu", 6 => "Từ chối", 7 => "Đã hủy", _ => "Trạng thái khác" };
                r.Target = "warrantyRequest";
                r.WebPath = $"/WarrantyWeb/RequestDetail/{r.Id}";
                break;
            case "warrantySchedules":
                r.Title = $"Lịch bảo hành #{r.Id}";
                r.StatusLabel = ScheduleLabel(r);
                r.Target = "warrantyRequest";
                r.TargetId = r.WarrantyRequestId!.Value;
                r.WebPath = $"/WarrantyWeb/RequestDetail/{r.TargetId}";
                break;
        }
    }

    private static string RepairLabel(int? status) => status switch
    {
        1 => "Chờ tiếp nhận", 2 => "Đã tiếp nhận", 3 => "Đã từ chối",
        4 => "Đã phân công", 5 => "Đang khảo sát", 6 => "Đã gửi báo giá",
        7 => "Đã duyệt báo giá", 8 => "Đang sửa chữa", 9 => "Đã hoàn thành sửa chữa",
        10 => "Đã thanh toán", 11 => "Đã hủy", _ => "Trạng thái khác"
    };

    private static string ScheduleLabel(ChatbotRecordDto r) => r.Status switch
    {
        1 => r.ConfirmedAt.HasValue ? "Đã xác nhận" : "Chờ khách xác nhận",
        2 => "Đã đổi lịch", 3 => "Đã hoàn thành", 4 => "Đã hủy", _ => "Trạng thái khác"
    };

    private static string Summarize(ChatbotRecordDto r)
    {
        var vi = CultureInfo.GetCultureInfo("vi-VN");
        var text = $"- {r.Title}: {r.StatusLabel}.";
        if (r.Amount.HasValue) text += $" Tổng tiền: {r.Amount.Value.ToString("N0", vi)} đ.";
        if (r.StartTime.HasValue && r.EndTime.HasValue)
            text += $" {r.StartTime.Value.AddHours(7):dd/MM/yyyy HH:mm} – {r.EndTime.Value.AddHours(7):dd/MM/yyyy HH:mm} (giờ VN).";
        if (r.WarrantyEndDate.HasValue) text += $" Ngày hết hạn: {r.WarrantyEndDate.Value:dd/MM/yyyy}.";
        if (r.ValidUntil.HasValue) text += $" Báo giá có hạn đến {r.ValidUntil.Value.AddHours(7):dd/MM/yyyy HH:mm} (giờ VN).";
        return text;
    }
}
