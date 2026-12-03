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
public sealed class TechnicianPartUsageReadController(
    FixNearDbContext db) : ControllerBase
{
    [HttpGet("{repairRequestId:int}/parts")]
    public async Task<IActionResult> GetParts(
        int repairRequestId)
    {
        if (repairRequestId <= 0)
        {
            return BadRequest(new
            {
                message = "Mã yêu cầu không hợp lệ."
            });
        }

        if (!int.TryParse(
            User.FindFirstValue(
                ClaimTypes.NameIdentifier),
            out var userId))
        {
            return Unauthorized();
        }

        // KIEM TRA PHAN CONG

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
                message = "Không tìm thấy công việc."
            });
        }

        // KIEM TRA THANH VIEN CUA HANG

        var isActiveMember = await db.TechnicianShop
            .AnyAsync(ts =>
                ts.ShopId == assignment.ShopId &&
                ts.TechnicianId ==
                    assignment.TechnicianId &&
                ts.Status ==
                    TechnicianShopStatus.Active &&
                ts.LeftAt == null);

        if (!isActiveMember)
            return Forbid();

        // LICH SU LINH KIEN DA SU DUNG

        var usages = await db.RepairPartUsage
            .AsNoTracking()
            .Where(u =>
                u.RepairRequestId == repairRequestId)
            .OrderByDescending(u => u.CreatedAt)
            .ThenByDescending(u =>
                u.RepairPartUsageId)
            .Select(u => new
            {
                u.RepairPartUsageId,
                u.RepairRequestId,
                u.RepairPartId,

                PartName = u.RepairPart.PartName,
                PartCode = u.RepairPart.PartCode,
                Unit = u.RepairPart.Unit,

                u.Quantity,
                u.UnitPriceAtUsage,
                u.Amount,
                u.Note,
                u.CreatedAt
            })
            .ToListAsync();

        // LINH KIEN THUOC BAO GIA DA DUYET

        var approvedDetails = await db.QuoteDetail
            .AsNoTracking()
            .Where(d =>
                d.Quote.RepairRequestId ==
                    repairRequestId &&
                d.Quote.Status ==
                    (int)QuoteStatus.Accepted &&
                d.Quote.CustomerResponse ==
                    (int)QuoteCustomerResponse.Accepted &&
                d.ItemType ==
                    (int)QuoteItemType.RepairPart &&
                d.RepairPartRefId.HasValue &&
                d.RepairPartRef != null)
            .Select(d => new
            {
                RepairPartId =
                    d.RepairPartRefId!.Value,

                PartName =
                    d.RepairPartRef!.PartName,

                PartCode =
                    d.RepairPartRef!.PartCode,

                Unit =
                    d.RepairPartRef!.Unit,

                IsActive =
                    d.RepairPartRef!.IsActive,

                d.Quantity,
                d.UnitPrice
            })
            .ToListAsync();

        // TONG HOP SO LUONG DA SU DUNG

        var usedQuantities = usages
            .GroupBy(u => u.RepairPartId)
            .ToDictionary(
                g => g.Key,
                g => g.Sum(u => u.Quantity));

        // TONG HOP LINH KIEN DUOC DUYET

        var approvedParts = approvedDetails
            .GroupBy(d => d.RepairPartId)
            .Select(g =>
            {
                var first = g.First();

                var approvedQuantity =
                    g.Sum(d => d.Quantity);

                var usedQuantity =
                    usedQuantities.TryGetValue(
                        g.Key,
                        out var quantity)
                        ? quantity
                        : 0m;

                var remainingQuantity =
                    approvedQuantity - usedQuantity;

                var prices = g
                    .Select(d => d.UnitPrice)
                    .Distinct()
                    .ToList();

                var hasPriceConflict =
                    prices.Count != 1 ||
                    prices[0] < 0;

                return new
                {
                    RepairPartId = g.Key,
                    first.PartName,
                    first.PartCode,
                    first.Unit,
                    first.IsActive,

                    ApprovedQuantity =
                        approvedQuantity,

                    UsedQuantity =
                        usedQuantity,

                    RemainingQuantity =
                        Math.Max(
                            0m,
                            remainingQuantity),

                    UnitPrice =
                        hasPriceConflict
                            ? (decimal?)null
                            : prices[0],

                    HasPriceConflict =
                        hasPriceConflict,

                    CanRecord =
                        first.IsActive &&
                        remainingQuantity > 0 &&
                        !hasPriceConflict
                };
            })
            .OrderBy(p => p.PartName)
            .ToList();

        return Ok(new
        {
            message =
                "Lấy thông tin linh kiện thành công.",

            data = usages,

            approvedParts,

            totalUsedAmount =
                usages.Sum(u => u.Amount)
        });
    }
}