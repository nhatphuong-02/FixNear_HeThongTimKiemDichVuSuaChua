using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class ChatController(FixNearDbContext db) : Controller
{
    [HttpGet] public IActionResult Index(int? conversationId) => conversationId > 0 ? RedirectToAction(nameof(Conversation), new { id = conversationId }) : View();
    [HttpGet] public IActionResult Conversation(int id) => id > 0 ? View(id) : NotFound();
    [HttpGet] public async Task<IActionResult> EligibleRepairs()
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var uid)) return Unauthorized();
        var repairs = await db.RepairRequest.AsNoTracking().Where(r => r.Customer.UserId == uid || r.Shop.ShopMembers.Any(sm => sm.Manager.UserId == uid && r.CreatedAt>=sm.JoinedAt && sm.Status == FixNear.Domain.Enums.ShopMemberStatus.Active && sm.LeftAt == null && (sm.ShopRole == FixNear.Domain.Enums.ShopRole.Owner || sm.ShopRole == FixNear.Domain.Enums.ShopRole.Manager)) || r.RepairAssignment.Any(a => a.Technician.UserId == uid && a.AssignmentStatus == 2)).OrderByDescending(r => r.RepairRequestId).Take(100).Select(r => new { r.RepairRequestId, r.Shop.ShopName, CustomerName = r.Customer.User.FullName, Services=r.RepairRequestService.Select(s=>s.Service.ServiceName).ToList(), r.CreatedAt }).ToListAsync();
        return Json(repairs);
    }
    [HttpGet] public IActionResult Create(int? repairRequestId) { ViewBag.RepairRequestId = repairRequestId; return View(); }
}
