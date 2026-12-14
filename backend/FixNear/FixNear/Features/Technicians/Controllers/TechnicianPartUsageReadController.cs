using System.Security.Claims;
using FixNear.Features.Technicians.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Features.Technicians.Controllers;

[ApiController]
[Authorize(Roles = "3")]
[Route("api/technician/repairs/{repairRequestId:int}/parts")]
public sealed class TechnicianPartUsageReadController(ITechnicianRepairService service) : ControllerBase
{
    [HttpGet]
    public async Task<IActionResult> Get(int repairRequestId)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId))
            return Unauthorized();
        if (repairRequestId <= 0) return BadRequest(new { message = "Yêu cầu không hợp lệ." });
        try
        {
            return Ok(await service.GetPartUsagesAsync(userId, repairRequestId));
        }
        catch (KeyNotFoundException e)
        {
            return NotFound(new { message = e.Message });
        }
        catch (UnauthorizedAccessException e)
        {
            return StatusCode(403, new { message = e.Message });
        }
    }
}
