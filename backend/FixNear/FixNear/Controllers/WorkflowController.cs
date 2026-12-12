using FixNear.Features.Partners.Exceptions;
using FixNear.Features.Partners.DTOs;
using FixNear.Features.Partners.Services;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;

namespace FixNear.Controllers;
[AutoValidateAntiforgeryToken, ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class WorkflowController(PartnerWorkflowService workflow) : Controller
{
    [HttpGet, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2,3,4")]
    public IActionResult Index(string? section, int? recordId)
    {
        var pages = WorkflowPages.ForUser(User);
        if (pages.Count == 0) return Forbid(WebAuthentication.Scheme);

        // Liên kết từ thông báo cũ vẫn mở được hồ sơ trong phạm vi API cho phép.
        if (string.IsNullOrEmpty(section) && recordId.HasValue)
            section = "history";
        if (string.IsNullOrEmpty(section)) return View("Overview", pages);

        var page = pages.FirstOrDefault(x => x.Key == section);
        if (page is null) return NotFound();
        return View(page);
    }
    [HttpGet, AllowAnonymous]
    public IActionResult Activate() => View(new ActivateManagerDto());
    [HttpPost, AllowAnonymous, EnableRateLimiting("manager-activation")]
    public async Task<IActionResult> Activate(ActivateManagerDto dto)
    {
        if (!ModelState.IsValid) return View(dto);
        try
        {
            await workflow.ActivateManager(dto);
            TempData["ActivationMessage"] = "Tài khoản quản lý đã được kích hoạt. Bạn có thể đăng nhập bằng mật khẩu vừa đặt.";
            return RedirectToAction("Login", "Account", new { area = "" });
        }
        catch (WorkflowException ex)
        {
            ModelState.AddModelError("", ex.Message);
            return View(dto);
        }
    }
}
