using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Reviews.Controllers;

[ApiController]
[Authorize(Roles = "1")]
[Route("api/customers/me/reviews")]
public sealed class MyReviewsController(FixNearDbContext db) : ControllerBase
{
    // Luôn lấy chủ sở hữu từ JWT; không nhận CustomerId/UserId do client truyền lên.
    [HttpGet]
    public async Task<IActionResult> Get([FromQuery] int? repairRequestId = null,
        [FromQuery] int page = 1, [FromQuery] int pageSize = 50)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId)) return Unauthorized();
        if (page < 1 || pageSize is < 1 or > 50 || (long)(page - 1) * pageSize > int.MaxValue || repairRequestId <= 0)
            return BadRequest(new { message = "Tham số tra cứu không hợp lệ." });
        if (repairRequestId.HasValue && !await db.RepairRequest.AnyAsync(r => r.RepairRequestId == repairRequestId && r.Customer.UserId == userId))
            return NotFound(new { message = "Không tìm thấy yêu cầu sửa chữa." });
        var query = db.Review.AsNoTracking().Where(r => r.Customer.UserId == userId);
        if (repairRequestId.HasValue) query = query.Where(r => r.RepairRequestId == repairRequestId.Value);
        var total = await query.CountAsync();
        var data = await query.OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.ReviewId)
            .Skip((page - 1) * pageSize).Take(pageSize)
            .Select(r => new {
                r.ReviewId, r.RepairRequestId, r.ReviewType, r.Rating, r.Comment, r.CreatedAt,
                r.Shop.ShopName,
                TechnicianName = r.Technician == null ? null : r.Technician.User.FullName,
                ServiceNames = r.RepairRequest.RepairRequestService.Select(s => s.Service.ServiceName).ToList(),
                Replies = r.ReviewReply.OrderBy(reply => reply.CreatedAt).Select(reply => new { reply.ReplyContent, reply.CreatedAt }).ToList()
            }).ToListAsync();
        return Ok(new { total, page, pageSize, data });
    }
}
