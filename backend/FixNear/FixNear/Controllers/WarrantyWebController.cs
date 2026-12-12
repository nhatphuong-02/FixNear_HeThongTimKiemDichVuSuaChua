using System.Text.Json;
using System.Text.Json.Nodes;
using FixNear.Features.Warranties.DTOs;
using FixNear.Features.Warranties.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class WarrantyWebController(IWarrantyService service, FixNearDbContext db) : Controller
{
    private static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web);

    // Các trang chỉ mở theo quyền. Service tiếp tục kiểm tra quyền trên từng hồ sơ.
    [HttpGet, Authorize(Roles = "1,2,4")]
    public IActionResult Index(int? requestId = null) => View("Index", "warranties");

    [HttpGet]
    public IActionResult Requests() => View("Index", "requests");

    [HttpGet, Authorize(Roles = "2,4")]
    public IActionResult Policies() => View("Index", "policies");

    [HttpGet, Authorize(Roles = "1,2,4")]
    public IActionResult Detail(int id)
    {
        if (id <= 0) return NotFound();
        ViewData["RecordId"] = id;
        return View("Detail", "warranties");
    }

    [HttpGet]
    public IActionResult RequestDetail(int id)
    {
        if (id <= 0) return NotFound();
        ViewData["RecordId"] = id;
        return View("Detail", "requests");
    }

    [HttpGet, Authorize(Roles = "1")]
    public IActionResult Claim(int id) => id > 0 ? View(id) : NotFound();

    // Chỉ bổ sung tên hiển thị sau khi Service đã giới hạn dữ liệu theo quyền.
    [HttpGet]
    public async Task<IActionResult> Data(string kind, int? id, int? shopId, int? requestId,
        bool? active, int? status, int page = 1, int policyKind = 1)
    {
        WarrantyResult result;
        switch (kind)
        {
            case "warranties" when !User.IsInRole("3"):
                result = id.HasValue ? await service.WarrantyDetail(User, id.Value)
                    : await service.ListWarranties(User, shopId, requestId, active, page);
                break;
            case "requests":
                result = id.HasValue ? await service.RequestDetail(User, id.Value)
                    : await service.ListRequests(User, shopId, status, page);
                break;
            case "policies" when (User.IsInRole("2") || User.IsInRole("4")) && shopId.HasValue:
                result = await service.ListPolicies(User, shopId.Value, page, 20, policyKind);
                break;
            default:
                return Forbid(WebAuthentication.Scheme);
        }

        if (result.StatusCode != 200) return StatusCode(result.StatusCode, result.Body);
        var body = JsonSerializer.SerializeToNode(result.Body, JsonOptions)!.AsObject();
        if (kind != "policies")
        {
            var rows = body["items"] is JsonArray items
                ? items.OfType<JsonObject>().ToList()
                : new List<JsonObject> { (body["warranty"] ?? body["request"])!.AsObject() };
            var shopIds = rows.Select(r => Number(r, "shopId")).Distinct().ToList();
            var shops = await db.Shop.AsNoTracking().Where(s => shopIds.Contains(s.ShopId))
                .ToDictionaryAsync(s => s.ShopId, s => s.ShopName);
            var technicianIds = rows.Select(r => Number(r, "technicianId")).Where(i => i > 0).Distinct().ToList();
            var technicians = await db.TechnicianProfile.AsNoTracking().Where(t => technicianIds.Contains(t.TechnicianId))
                .Select(t => new { t.TechnicianId, t.User.FullName })
                .ToDictionaryAsync(t => t.TechnicianId, t => t.FullName);
            var warrantyIds = rows.Select(r => Number(r, "warrantyId")).Distinct().ToList();
            var covered = await (from w in db.Warranty.AsNoTracking()
                                 join d in db.QuoteDetail.AsNoTracking() on w.QuoteDetailId equals (int?)d.QuoteDetailId
                                 where warrantyIds.Contains(w.WarrantyId)
                                 select new { w.WarrantyId, d.Description }).ToDictionaryAsync(x => x.WarrantyId, x => x.Description);
            foreach (var row in rows)
            {
                row["shopName"] = shops.GetValueOrDefault(Number(row, "shopId"));
                row["technicianName"] = technicians.GetValueOrDefault(Number(row, "technicianId"));
                row["coveredName"] = covered.GetValueOrDefault(Number(row, "warrantyId"));
            }
            if (body["history"] is JsonArray history)
            {
                var actors = history.OfType<JsonObject>().Select(h => Number(h, "changedByUserId")).Distinct().ToList();
                var names = await db.User.AsNoTracking().Where(u => actors.Contains(u.UserId))
                    .ToDictionaryAsync(u => u.UserId, u => u.FullName);
                foreach (var h in history.OfType<JsonObject>()) h["actorName"] = names.GetValueOrDefault(Number(h, "changedByUserId"));
            }
            if (body["address"] is JsonObject address)
            {
                var provinceId = Number(address, "provinceId");
                var wardId = Number(address, "wardId");
                address["provinceName"] = await db.Province.Where(p => p.ProvinceId == provinceId).Select(p => p.ProvinceName).FirstOrDefaultAsync();
                address["wardName"] = await db.Ward.Where(w => w.WardId == wardId).Select(w => w.WardName).FirstOrDefaultAsync();
            }
        }
        return Json(body);
    }

    private static int Number(JsonObject row, string key) => row[key]?.GetValue<int>() ?? 0;
}
