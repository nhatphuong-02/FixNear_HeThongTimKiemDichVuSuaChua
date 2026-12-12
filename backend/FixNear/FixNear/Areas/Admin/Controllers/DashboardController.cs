using FixNear.Domain.Enums;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Areas.Admin.Controllers;

[Area("Admin")]
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class DashboardController(FixNearDbContext db) : Controller
{
    [HttpGet]
    public async Task<IActionResult> Index()
    {
        var model = new FixNear.Web.ViewModels.AdminDashboardPage(
            await db.User.CountAsync(),
            await db.Shop.CountAsync(),
            await db.TechnicianProfile.CountAsync(),
            await db.ManagerProfile.CountAsync(p => p.IsPartner),
            await db.PartnerRequests.CountAsync(r => r.State == RequestState.PendingAdmin),
            await db.Complaints.CountAsync(c => c.IsOpen),
            await db.CatalogProposals.CountAsync(c => c.State == 1),
            await db.RepairRequest.CountAsync());
        return View(model);
    }

    [HttpGet]
    public IActionResult Operations() => RedirectToAction(nameof(Index));
}
