using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.Security;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.ViewModels;
using Microsoft.EntityFrameworkCore;

using FixNear.Domain.Models;
using Microsoft.AspNetCore.Mvc;
using System.Diagnostics;

namespace FixNear.Controllers
{
    public class HomeController(FixNearDbContext db) : Controller
    {
        public async Task<IActionResult> Index()
        {
            if (User.IsInRole("4")) return RedirectToAction("Index", "Dashboard", new { area = "Admin" });
            if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var uid) || (!User.IsInRole("1") && !User.IsInRole("2") && !User.IsInRole("3"))) return View();
            var tech = User.IsInRole("3");
            var requests = db.RepairRequest.AsNoTracking();
            int shops;
            if (tech)
            {
                requests = requests.Where(r => r.RepairAssignment.Any(a => a.Technician.UserId == uid));
                shops = await db.TechnicianShop.CountAsync(t => t.Technician.UserId == uid && t.Status == TechnicianShopStatus.Active && t.LeftAt == null);
            }
            else if (User.IsInRole("1"))
            {
                requests = requests.Where(r => r.Customer.UserId == uid);
                shops = await requests.Select(r => r.ShopId).Distinct().CountAsync();
            }
            else
            {
                var memberships = db.ShopMember.Where(m => m.Manager.UserId == uid && m.Status == ShopMemberStatus.Active && m.LeftAt == null && (m.ShopRole == ShopRole.Owner || m.ShopRole == ShopRole.Manager));
                shops = await memberships.Select(m => m.ShopId).Distinct().CountAsync();
                requests = requests.Where(r => memberships.Any(m => m.ShopId == r.ShopId && r.CreatedAt >= m.JoinedAt));
            }
            var projected = requests.Select(r => new { r.RepairRequestId, r.CreatedAt, r.Status, Shop = r.Shop.ShopName,
                Customer = r.Customer.User.FullName, Description = r.Description ?? "Yêu cầu sửa chữa",
                Assignment = tech ? r.RepairAssignment.Where(a => a.Technician.UserId == uid).OrderByDescending(a => a.RepairAssignmentId).Select(a => (int?)a.AssignmentStatus).FirstOrDefault() : null });
            var pendingRows = projected.Where(r => tech ? r.Assignment == 1 && r.Status != 3 && r.Status != 9 && r.Status != 10 && r.Status != 11 : r.Status == 1);
            var activeRows = projected.Where(r => (r.Status == 2 || (r.Status >= 4 && r.Status <= 9)) && (!tech || r.Assignment == 2));
            var finishedRows = projected.Where(r => r.Status == 10 && (!tech || r.Assignment == 2));
            var pending = await pendingRows.CountAsync();
            var active = await activeRows.CountAsync();
            var finished = await finishedRows.CountAsync();
            var jobs = new List<RoleHomeJob>();
            if (tech)
            {
                foreach (var group in new[] { pendingRows, activeRows, finishedRows })
                    jobs.AddRange(await group.OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.RepairRequestId).Take(8)
                        .Select(r => new RoleHomeJob(r.RepairRequestId, r.Shop, r.Customer, r.Description, r.Status, r.Assignment)).ToListAsync());
            }
            else
                jobs = await projected.OrderBy(r => r.Status == 10 || r.Status == 3 || r.Status == 11 ? 1 : 0).ThenByDescending(r => r.CreatedAt).ThenByDescending(r => r.RepairRequestId).Take(6)
                    .Select(r => new RoleHomeJob(r.RepairRequestId, r.Shop, r.Customer, r.Description, r.Status, r.Assignment)).ToListAsync();
            var result = new RoleHomePage(shops, pending, active, finished, jobs);
            if (User.IsInRole("2"))
            {
                var accessible = Access.Shops(db, uid);
                result = result with { PendingWarrantyCount = await db.WarrantyRequest.CountAsync(r => r.Status == 1 && accessible.Any(m => m.ShopId == r.Warranty.RepairRequest.ShopId)) };
            }
            if (User.IsInRole("2") && User.HasClaim("fixnear_partner", "true"))
            {
                var localNow = DateTime.UtcNow.AddHours(7);
                var month = new DateTime(localNow.Year, localNow.Month, 1);
                var start = month.AddHours(-7);
                var end = month.AddMonths(1).AddHours(-7);
                var owned = Access.Shops(db, uid).Where(m => m.ShopRole == ShopRole.Owner && m.Manager.IsPartner);
                var daily = await db.Payment.AsNoTracking().Where(p => p.Status == 2 && p.PaidAt >= start && p.PaidAt < end &&
                    owned.Any(m => m.ShopId == p.Invoice.ShopId && p.PaidAt >= m.JoinedAt && p.Invoice.IssuedAt >= m.JoinedAt))
                    .GroupBy(p => p.PaidAt!.Value.AddHours(7).Day).Select(g => new { Day = g.Key, Amount = g.Sum(p => p.Amount) }).ToListAsync();
                var days = DateTime.DaysInMonth(month.Year, month.Month);
                result = result with { Revenue = Enumerable.Range(0, (days + 6) / 7).Select(i => new RevenueBucket($"{i * 7 + 1}–{Math.Min((i + 1) * 7, days)}", daily.Where(d => (d.Day - 1) / 7 == i).Sum(d => d.Amount))).ToList() };
            }
            return View(result);
        }

        [HttpGet]
        public IActionResult About() => User.IsInRole("4")
            ? RedirectToAction("Index", "Dashboard", new { area = "Admin" })
            : View();

        public IActionResult Privacy()
        {
            return View();
        }

        [ResponseCache(
            Duration = 0,
            Location = ResponseCacheLocation.None,
            NoStore = true)]
        public IActionResult Error()
        {
            return View(new ErrorViewModel
            {
                RequestId = Activity.Current?.Id
                            ?? HttpContext.TraceIdentifier
            });
        }
    }
}
