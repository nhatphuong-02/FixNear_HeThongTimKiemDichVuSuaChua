using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using FixNear.Domain.Enums;
using FixNear.Enums;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Technicians.Controllers;

[ApiController]
[Authorize(Roles = "3")]
[Route("api/technician/repairs")]
public sealed class TechnicianQuoteReadController(
    FixNearDbContext db) : ControllerBase
{
    [HttpGet("{repairRequestId:int}/quotes")]
    public async Task<IActionResult> GetQuotes(
        int repairRequestId)
    {
        if (repairRequestId <= 0)
            return BadRequest(new
            {
                message = "Mã yêu cầu không hợp lệ."
            });

        if (!int.TryParse(
            User.FindFirstValue(
                ClaimTypes.NameIdentifier),
            out var userId))
        {
            return Unauthorized();
        }

        var assignment = await db.RepairAssignment
            .AsNoTracking()
            .Where(a =>
                a.RepairRequestId == repairRequestId &&
                a.Technician.UserId == userId &&
                a.AssignmentStatus ==
                    (int)RepairAssignmentStatus.Accepted &&
                a.Technician.User.Status == 1 &&
                a.Technician.TechnicianStatus == 1)
            .OrderByDescending(a =>
                a.RepairAssignmentId)
            .Select(a => new
            {
                a.TechnicianId,
                a.RepairRequest.ShopId
            })
            .FirstOrDefaultAsync();

        if (assignment == null)
        {
            return NotFound(new
            {
                message = "Không tìm thấy công việc đã nhận."
            });
        }

        var isActiveMember = await db.TechnicianShop
            .AnyAsync(ts =>
                ts.ShopId == assignment.ShopId &&
                ts.TechnicianId ==
                    assignment.TechnicianId &&
                ts.Status == TechnicianShopStatus.Active &&
                ts.LeftAt == null);

        if (!isActiveMember)
            return Forbid();

        var quotes = await db.Quote
            .AsNoTracking()
            .Where(q =>
                q.RepairRequestId == repairRequestId &&
                q.TechnicianId == assignment.TechnicianId)
            .OrderByDescending(q => q.QuoteId)
            .Select(q => new
            {
                q.QuoteId,
                q.RepairRequestId,
                q.Status,
                q.CustomerResponse,
                q.IsSupplemental
            })
            .ToListAsync();

        return Ok(new
        {
            message = "Lấy danh sách báo giá thành công.",
            data = quotes
        });
    }
}