using System.Security.Claims;
using FixNear.Features.Technicians.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Features.Technicians.Controllers;

[ApiController]
[Authorize(Roles = "3")]
[Route("api/technician/repairs/{repairRequestId:int}/quotes")]
public sealed class TechnicianQuoteReadController(ITechnicianRepairService service) : ControllerBase
{
    [HttpGet]
    public async Task<IActionResult> Get(int repairRequestId)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId)) return Unauthorized();
        if (repairRequestId <= 0) return BadRequest(new { message = "Yêu cầu không hợp lệ." });
        try
        {
            return Ok(await service.GetQuotesAsync(userId, repairRequestId));
        }
        catch (KeyNotFoundException error)
        {
            return NotFound(new { message = error.Message });
        }
        catch (UnauthorizedAccessException error)
        {
            return StatusCode(403, new { message = error.Message });
        }
    }
}
