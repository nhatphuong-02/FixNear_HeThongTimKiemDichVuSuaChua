using System.Security.Claims;
using System.Text.Json;
using FixNear.Features.Warranties.Interfaces;
using FixNear.Domain.Enums;
using FixNear.Features.Shops.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class ScheduleWebController(FixNearDbContext db, IShopService shops, IWarrantyService warranties) : Controller
{
    [HttpGet]
    public async Task<IActionResult> Index(DateOnly? from, DateOnly? to, int? shopId, bool history = true, int page = 1, CancellationToken cancellationToken = default)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId) ||
            !int.TryParse(User.FindFirstValue(ClaimTypes.Role), out var role)) return Forbid();
        if (!ModelState.IsValid || page < 1) return BadRequest("Bộ lọc lịch không hợp lệ.");
        var today = DateOnly.FromDateTime(DateTime.UtcNow.AddHours(7));
        var start = from ?? (history ? today.AddDays(-7) : today);
        if (start.Year < 1900 || start.Year > 9998) return BadRequest("Ngày bắt đầu không hợp lệ.");
        var end = to ?? (from.HasValue ? start.AddDays(6) : today.AddDays(6));
        if (end.Year > 9998 || end < start || end.DayNumber - start.DayNumber > 92) return BadRequest("Chọn khoảng ngày tối đa 93 ngày.");
        // Dates shown in Vietnam (UTC+7); persisted timestamps follow the existing UTC contract.
        var utcStart = start.ToDateTime(TimeOnly.MinValue, DateTimeKind.Utc).AddHours(-7);
        var utcEnd = end.AddDays(1).ToDateTime(TimeOnly.MinValue, DateTimeKind.Utc).AddHours(-7);
        var query = db.RepairSchedule.AsNoTracking().Where(s => s.StartTime < utcEnd && s.EndTime > utcStart);
        var choices = new List<ScheduleShopChoice>();
        switch (role)
        {
            case 1:
                query = query.Where(s => s.RepairRequest.Customer.UserId == userId && s.CustomerConfirmedAt != null);
                break;
            case 2:
                var managed = db.ShopMember.AsNoTracking().Where(sm => sm.Manager.UserId == userId && sm.Status == ShopMemberStatus.Active && sm.LeftAt == null && (sm.ShopRole == ShopRole.Owner || sm.ShopRole == ShopRole.Manager));
                query = query.Where(s => managed.Any(sm => sm.ShopId == s.RepairRequest.ShopId));
                choices = (await shops.GetMyShopsAsync(userId)).Select(s => new ScheduleShopChoice(s.ShopId, s.ShopName)).DistinctBy(s => s.Id).ToList();
                if (shopId.HasValue && !choices.Any(s => s.Id == shopId.Value)) return Forbid();
                if (shopId.HasValue) query = query.Where(s => s.RepairRequest.ShopId == shopId.Value);
                break;
            case 3:
                query = query.Where(s => s.Technician.UserId == userId && s.CustomerConfirmedAt != null);
                break;
            case 4:
                // Admin has an explicit read-only system oversight page, not a new mobile API.
                break;
            default: return Forbid();
        }
        if (!history) query = query.Where(s => s.IsCurrent && (s.Status == (int)RepairScheduleStatus.Scheduled || s.Status == (int)RepairScheduleStatus.Rescheduled) && s.RepairRequest.Status != (int)RepairRequestStatus.Cancelled && s.RepairRequest.Status != (int)RepairRequestStatus.Rejected && s.RepairRequest.Status != (int)RepairRequestStatus.Completed && s.RepairRequest.Status != (int)RepairRequestStatus.Paid);
        // Dùng chính Service của API /api/warranty-schedules để lấy lịch đúng phạm vi.
        // Service loại lịch chờ đối với Customer/Technician và chỉ trả lịch hiện hành.
        var warrantyRows = await GetWarrantyRows(utcStart, utcEnd, shopId, cancellationToken);
        if (!history)
        {
            var now = DateTime.UtcNow;
            query = query.Where(s => s.EndTime > now);
            warrantyRows = warrantyRows.Where(s => s.EndTime > now).ToList();
        }

        const int size = 30;
        var total = await query.CountAsync(cancellationToken) + warrantyRows.Count;
        var pages = Math.Max(1, (int)Math.Ceiling(total / (double)size));
        page = Math.Min(page, pages);

        // Trộn trước khi phân trang để không bỏ sót lịch bảo hành giữa hai lịch sửa chữa.
        var repairRows = await query.OrderBy(s => s.StartTime).ThenBy(s => s.RepairScheduleId)
            .Take(page * size)
            .Select(s => new ScheduleRow(s.RepairRequestId, s.RepairRequest.ShopId, s.RepairRequest.Shop.ShopName,
                s.RepairRequest.Customer.User.FullName, s.Technician.User.FullName, s.RepairRequest.Description,
                s.StartTime, s.EndTime, s.Status, s.IsCurrent, s.CustomerConfirmedAt,
                s.RepairRequest.RepairRequestService.OrderBy(x => x.ServiceId).Select(x => x.Service.ServiceName).ToList(), null, null, s.TechnicianId))
            .ToListAsync(cancellationToken);
        var rows = repairRows.Concat(warrantyRows)
            .OrderBy(s => s.StartTime)
            .ThenBy(s => s.IsWarranty)
            .Skip((page - 1) * size)
            .Take(size)
            .ToList();
        return View(new SchedulePage(role, start, end, shopId, history, page, pages, total, choices, rows));
    }

    // Dữ liệu JSON của Service được đọc theo hợp đồng V13; chỉ tra cứu tên cho các lịch đã được cấp quyền.
    private async Task<List<ScheduleRow>> GetWarrantyRows(DateTime from, DateTime to, int? shopId, CancellationToken cancellationToken)
    {
        var rows = new List<ScheduleRow>();
        var options = new JsonSerializerOptions(JsonSerializerDefaults.Web);
        for (var page = 1; ; page++)
        {
            cancellationToken.ThrowIfCancellationRequested();
            var result = await warranties.ListSchedules(User, new DateTimeOffset(from), new DateTimeOffset(to), shopId, page, 100);
            if (result.StatusCode != 200)
                throw new InvalidOperationException("Không thể tải lịch bảo hành.");
            var body = JsonSerializer.SerializeToElement(result.Body, options);
            var slots = body.GetProperty("items").Deserialize<List<WarrantySlot>>(options) ?? new();
            var requestIds = slots.Select(s => s.WarrantyRequestId).Distinct().ToList();
            var requestInfo = await db.WarrantyRequest.AsNoTracking()
                .Where(r => requestIds.Contains(r.WarrantyRequestId))
                .Select(r => new
                {
                    r.WarrantyRequestId,
                    ShopName = r.Warranty.RepairRequest.Shop.ShopName,
                    CustomerName = r.Customer.User.FullName,
                    r.IssueDescription,
                    CoveredName = db.QuoteDetail.Where(d => d.QuoteDetailId == r.Warranty.QuoteDetailId)
                        .Select(d => d.Description).FirstOrDefault()
                })
                .ToDictionaryAsync(r => r.WarrantyRequestId, cancellationToken);
            var techIds = slots.Select(s => s.TechnicianId).Distinct().ToList();
            var techNames = await db.TechnicianProfile.AsNoTracking()
                .Where(t => techIds.Contains(t.TechnicianId))
                .Select(t => new { t.TechnicianId, t.User.FullName })
                .ToDictionaryAsync(t => t.TechnicianId, t => t.FullName, cancellationToken);
            foreach (var slot in slots)
            {
                if (!requestInfo.TryGetValue(slot.WarrantyRequestId, out var info)) continue;
                rows.Add(new ScheduleRow(slot.RepairRequestId, slot.ShopId, info.ShopName, info.CustomerName,
                    techNames.GetValueOrDefault(slot.TechnicianId) ?? "Chưa cập nhật", info.IssueDescription,
                    slot.StartTime, slot.EndTime, 1, true, slot.CustomerConfirmedAt,
                    new List<string> { info.CoveredName ?? "Bảo hành thiết bị" }, slot.WarrantyRequestId, slot.WarrantyScheduleId, slot.TechnicianId));
            }
            if (slots.Count == 0 || page * 100 >= body.GetProperty("total").GetInt32()) break;
        }
        return rows;
    }

    public sealed record WarrantySlot(int WarrantyScheduleId, int WarrantyRequestId, int TechnicianId,
        int ShopId, int RepairRequestId, DateTime StartTime, DateTime EndTime, DateTime? CustomerConfirmedAt);
}
