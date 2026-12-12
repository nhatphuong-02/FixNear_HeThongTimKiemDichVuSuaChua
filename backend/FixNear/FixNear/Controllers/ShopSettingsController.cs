using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.Security;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class ShopSettingsController(FixNearDbContext db) : Controller
{
    [HttpGet]
    [Authorize(Roles = "4")]
    public IActionResult Platform() => View();

    [HttpGet]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Travel(int? shopId)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId))
            return Forbid(WebAuthentication.Scheme);

        // Danh sách giới hạn theo thành viên hiện hành; API Fees kiểm tra lại khi lưu.
        var rows = await Access.Shops(db, userId)
            .Select(m => new
            {
                m.ShopId,
                m.Shop.ShopName,
                CanEdit = m.Shop.IsVerified && (m.Shop.Status == 1 || m.Shop.Status == 2)
            })
            .Distinct()
            .OrderBy(s => s.ShopName)
            .ToListAsync();
        var shops = rows.Select(s => new ShopSettingChoice(s.ShopId, s.ShopName, s.CanEdit)).ToList();

        if (shopId.HasValue && !shops.Any(s => s.Id == shopId.Value))
            return NotFound();

        return View(new ShopSettingsPage(shops, shopId ?? shops.FirstOrDefault()?.Id));
    }
}
