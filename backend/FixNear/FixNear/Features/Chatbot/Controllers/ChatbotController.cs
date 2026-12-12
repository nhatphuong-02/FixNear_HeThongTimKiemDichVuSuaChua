using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.Persistence;
using FixNear.Features.Chatbot.DTOs;
using FixNear.Features.Chatbot.Interfaces;
using FixNear.Features.Chatbot.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Chatbot.Controllers;

[ApiController]
[Authorize(Roles = "1,2,3,4")]
[Route("api/chatbot/conversations")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class ChatbotController(
    IChatbotService service,
    IChatbotLookupService lookup,
    FixNearDbContext db) : ControllerBase
{
    // UserId chỉ lấy từ JWT đã xác thực, không lấy từ body hoặc Gemini.
    private async Task<IActionResult> ExecuteAsync(Func<int, Task<IActionResult>> action)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var userId)) return Unauthorized();
        // Kiểm tra lại tài khoản và vai trò hiện tại, không tin vai trò cũ trong JWT.
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.Role), out var role) ||
            !await db.User.AsNoTracking().AnyAsync(u => u.UserId == userId &&
                u.RoleType == role && u.Status == (int)UserStatus.Active, HttpContext.RequestAborted))
        {
            return Forbid();
        }

        try { return await action(userId); }
        catch (KeyNotFoundException ex) { return NotFound(new { message = ex.Message }); }
        catch (ArgumentException ex) { return BadRequest(new { message = ex.Message }); }
        catch (ChatbotConflictException ex) { return Conflict(new { message = ex.Message }); }
        catch (DbUpdateConcurrencyException) { return Conflict(new { message = "Hội thoại vừa thay đổi. Vui lòng tải lại trước khi gửi tiếp." }); }
    }

    [HttpPost]
    [EnableRateLimiting("chatbot-write")]
    public Task<IActionResult> Create(ChatbotConversationInput input, CancellationToken ct) =>
        ExecuteAsync(async uid => StatusCode(201, await service.CreateAsync(uid, input, ct)));

    [HttpGet]
    public Task<IActionResult> List([FromQuery] int page = 1, CancellationToken ct = default) =>
        ExecuteAsync(async uid => page is < 1 or > 1000 ? BadRequest(new { message = "Page không hợp lệ." }) : Ok(await service.ListAsync(uid, page, ct)));

    // Danh sách cửa hàng cho bộ lọc Web/Mobile; không cho client chọn UserId hay role.
    [HttpGet("context")]
    public Task<IActionResult> Context([FromQuery] string? keyword, CancellationToken ct) =>
        ExecuteAsync(async uid => Ok(await lookup.ContextAsync(uid, keyword, ct)));

    [HttpGet("{id:int}")]
    public Task<IActionResult> Detail(int id, CancellationToken ct) =>
        ExecuteAsync(async uid => Ok(await service.DetailAsync(uid, id, ct)));

    [HttpGet("{id:int}/messages")]
    public Task<IActionResult> Messages(int id, [FromQuery] int? beforeId, CancellationToken ct) =>
        ExecuteAsync(async uid => Ok(await service.MessagesAsync(uid, id, beforeId, ct)));

    [HttpPost("{id:int}/messages")]
    [EnableRateLimiting("chatbot-write")]
    [RequestSizeLimit(16 * 1024)]
    public Task<IActionResult> Send(int id, ChatbotMessageRequestDto input, CancellationToken ct) =>
        ExecuteAsync(async uid => Ok(await service.SendAsync(uid, id, input, ct)));

    [HttpPatch("{id:int}")]
    public Task<IActionResult> Rename(int id, ChatbotRenameInput input, CancellationToken ct) =>
        ExecuteAsync(async uid => { await service.RenameAsync(uid, id, input, ct); return NoContent(); });

    [HttpDelete("{id:int}")]
    public Task<IActionResult> Delete(int id, CancellationToken ct) =>
        ExecuteAsync(async uid => { await service.DeleteAsync(uid, id, ct); return NoContent(); });
}
