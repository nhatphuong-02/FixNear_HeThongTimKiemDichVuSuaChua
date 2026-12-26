using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Notifications.Controllers;

[ApiController, Authorize(Roles = "1,2,3,4")]
[Route("api/notifications/me")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class NotificationReadDetailController(FixNearDbContext db) : ControllerBase
{
    // notificationId từ FCM chỉ là gợi ý điều hướng, không phải bằng chứng quyền truy cập.
    [HttpGet("{id:int}")]
    public async Task<IActionResult> Detail(int id)
    {
        var uid = User.UserId();
        var n = await db.UserNotification.AsNoTracking()
            .Where(x => x.UserNotificationId == id && x.UserId == uid && x.User.Status == 1)
            .Select(x => new { x.UserNotificationId, x.NotificationId, x.Notification.Title,
                x.Notification.Body, x.Notification.RefType, x.Notification.RefId,
                x.IsRead, x.ReadAt, x.CreatedAt }).SingleOrDefaultAsync();
        if (n == null) return NotFound();
        var refId = n.RefId ?? 0;
        int? repair = n.RefType switch
        {
            2 => refId,
            3 => await db.RepairAssignment.Where(x => x.RepairAssignmentId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            4 => await db.RepairSchedule.Where(x => x.RepairScheduleId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            5 => await db.Quote.Where(x => x.QuoteId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            6 => await db.Invoice.Where(x => x.InvoiceId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            7 => await db.Payment.Where(x => x.PaymentId == refId).Select(x => (int?)x.Invoice.RepairRequestId).FirstOrDefaultAsync(),
            8 => await db.Review.Where(x => x.ReviewId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            9 => await db.Warranty.Where(x => x.WarrantyId == refId).Select(x => (int?)x.RepairRequestId).FirstOrDefaultAsync(),
            10 => await db.WarrantyRequest.Where(x => x.WarrantyRequestId == refId).Select(x => (int?)x.Warranty.RepairRequestId).FirstOrDefaultAsync(),
            _ => null
        };
        // Chỉ bổ sung shop/assignment để mở đúng màn nếu người dùng hiện vẫn thuộc phạm vi hồ sơ.
        var scope = db.RepairRequest.AsNoTracking().Where(x => x.RepairRequestId == repair);
        if (User.IsInRole("1")) scope = scope.Where(x => x.Customer.UserId == uid);
        else if (User.IsInRole("2"))
        {
            var shops = Access.Shops(db, uid);
            scope = scope.Where(x => shops.Any(s => s.ShopId == x.ShopId));
        }
        else if (User.IsInRole("3")) scope = scope.Where(x => x.RepairAssignment.Any(a => a.Technician.UserId == uid));
        var context = await scope.Select(x => new { x.RepairRequestId, x.ShopId }).FirstOrDefaultAsync();
        int? assignment = User.IsInRole("3") && context != null
            ? await db.RepairAssignment.Where(x => x.RepairRequestId == context.RepairRequestId && x.Technician.UserId == uid)
                .OrderByDescending(x => x.RepairAssignmentId).Select(x => (int?)x.RepairAssignmentId).FirstOrDefaultAsync()
            : null;
        return Ok(new { n.UserNotificationId, n.NotificationId, n.Title, n.Body, n.RefType, n.RefId,
            n.IsRead, n.ReadAt, n.CreatedAt, context?.ShopId, repairRequestId = context?.RepairRequestId,
            assignmentId = assignment });
    }
}
