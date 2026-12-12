using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Features.Shops.Interfaces;
using FixNear.Features.Technicians.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.Security;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2,3")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class MyShopsController(IShopService shops, ITechnicianService technicians, FixNearDbContext db) : Controller
{
    [HttpGet]
    public async Task<IActionResult> Index()
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var id))
            return Forbid();

        var manager = User.IsInRole("2");
        var rows = manager
            ? (await shops.GetMyShopsAsync(id)).Select(s => new MyShopRow(s.ShopId, s.ShopName, s.Phone, s.Description, s.CurrentUserRole.ToString(), s.IsVerified)).ToList()
            : (await technicians.GetMyShopsAsync(id)).Select(s => new MyShopRow(s.ShopId, s.ShopName, s.Phone, null, s.IsPrimary ? "Cửa hàng chính" : "Cửa hàng hợp tác", null)).ToList();

        var ids = rows.Select(s => s.Id).ToArray();
        var media = await db.Shop.AsNoTracking().Where(s => ids.Contains(s.ShopId) && (manager || (s.IsVerified && s.Status == 1)))
            .Select(s => new { s.ShopId, s.LogoUrl, s.Description }).ToListAsync();
        var images = await db.ShopImage.AsNoTracking().Where(i => ids.Contains(i.ShopId) && (manager || (i.Shop.IsVerified && i.Shop.Status == 1)))
            .OrderByDescending(i => i.IsPrimary).ThenBy(i => i.DisplayOrder)
            .Select(i => new { i.ShopId, i.ImageUrl }).ToListAsync();
        rows = rows.Select(s => s with
        {
            LogoUrl = media.FirstOrDefault(m => m.ShopId == s.Id)?.LogoUrl,
            Description = media.FirstOrDefault(m => m.ShopId == s.Id)?.Description,
            CoverUrl = images.FirstOrDefault(i => i.ShopId == s.Id)?.ImageUrl
        }).ToList();
        return View(new MyShopsPage(manager, rows));
    }

    [HttpGet]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Manage(int id)
    {
        var choices = await Choices();
        var selected = choices.FirstOrDefault(s => s.Id == id);
        if (selected is null) return NotFound();
        return View(new ShopManagementPage(choices, selected));
    }

    [HttpGet]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Team(int? shopId)
    {
        var choices = await Choices();
        var selected = shopId.HasValue ? choices.FirstOrDefault(s => s.Id == shopId) : choices.FirstOrDefault();
        if (shopId.HasValue && selected is null) return NotFound();
        return View(new ShopManagementPage(choices, selected));
    }

    [HttpGet, Authorize(Roles = "2")]
    public async Task<IActionResult> TeamDetail(int shopId, int id, string kind = "technicians")
    {
        if (id <= 0 || kind is not ("technicians" or "members")) return NotFound();
        var choices = await Choices();
        var shop = choices.FirstOrDefault(s => s.Id == shopId);
        if (shop is null) return NotFound();
        ViewBag.RecordId = id;
        ViewBag.Kind = kind;
        return View(new ShopManagementPage(choices, shop));
    }

    [HttpGet, Authorize(Roles = "2")]
    public async Task<IActionResult> Invite(int shopId)
    {
        var choices = await Choices();
        var shop = choices.FirstOrDefault(s => s.Id == shopId);
        return shop is null ? NotFound() : View(new ShopManagementPage(choices, shop));
    }

    [HttpGet, Authorize(Roles = "2")]
    public async Task<IActionResult> Catalog(int? shopId, string kind = "services")
    {
        if (kind is not ("services" or "inventory")) return NotFound();
        var choices = await Choices();
        var shop = shopId.HasValue ? choices.FirstOrDefault(s => s.Id == shopId) : choices.FirstOrDefault();
        if (shopId.HasValue && shop is null) return NotFound();
        ViewBag.Kind = kind;
        return View(new ShopManagementPage(choices, shop));
    }

    [HttpGet, Authorize(Roles = "2,3")]
    public async Task<IActionResult> Shifts(int? shopId, int? technicianId)
    {
        var choices = User.IsInRole("2") ? await Choices() : new List<ShopManagementChoice>();
        var shop = shopId.HasValue ? choices.FirstOrDefault(s => s.Id == shopId) : choices.FirstOrDefault();
        if (User.IsInRole("2") && shopId.HasValue && shop is null) return NotFound();
        ViewBag.TechnicianId = technicianId;
        return View(new ShopManagementPage(choices, shop));
    }

    [HttpGet, Authorize(Roles = "3")]
    public IActionResult Invitations(int? id) => View(model: id);

    // Quyền Owner phải dựa trên từng cửa hàng, không dựa trên nhãn Partner.
    private async Task<List<ShopManagementChoice>> Choices()
    {
        return await Access.Shops(db, User.UserId()).AsNoTracking()
            .OrderBy(m => m.Shop.ShopName)
            .Select(m => new ShopManagementChoice(m.ShopId, m.Shop.ShopName, m.ShopRole == ShopRole.Owner))
            .ToListAsync();
    }
}
