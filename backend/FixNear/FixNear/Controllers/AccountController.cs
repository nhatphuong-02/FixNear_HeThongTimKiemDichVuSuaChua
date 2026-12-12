using System.Security.Claims;
using FixNear.Features.Auth.DTOs;
using FixNear.Features.Auth.Interfaces;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Controllers;

[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class AccountController(IAuthService auth, ILogger<AccountController> logger) : Controller
{
    [HttpGet] public IActionResult Login(string? returnUrl = null) { ViewBag.ReturnUrl = returnUrl; return View(); }
    [HttpPost, Microsoft.AspNetCore.RateLimiting.EnableRateLimiting("session-refresh")]
    public async Task<IActionResult> Login(LoginRequestDto request, string? returnUrl = null)
    {
        ViewBag.ReturnUrl = returnUrl;
        if (string.IsNullOrWhiteSpace(request.Email) == string.IsNullOrWhiteSpace(request.Phone))
            ModelState.AddModelError("", "Nhập đúng một email hoặc số điện thoại.");
        if (!ModelState.IsValid) return View(request);
        try
        {
            request.Email = string.IsNullOrWhiteSpace(request.Email) ? null : request.Email.Trim().ToLowerInvariant();
            request.Phone = string.IsNullOrWhiteSpace(request.Phone) ? null : request.Phone.Trim();
            var result = await auth.LoginAsync(request);
            if (result.RoleType is < 1 or > 4) throw new InvalidOperationException();
            await auth.IssueSessionAsync(result);
            var identity = new ClaimsIdentity(new[] {
                new Claim(ClaimTypes.NameIdentifier, result.UserId.ToString()),
                new Claim(ClaimTypes.Name, result.FullName),
                new Claim(ClaimTypes.Role, result.RoleType.ToString()),
                new Claim("fixnear_session", FixNear.Infrastructure.Security.TokenHash.Compute(result.RefreshToken!)),
                new Claim("fixnear_refresh", result.RefreshToken!),
                new Claim("fixnear_partner", result.IsPartner ? "true" : "false")
            }, WebAuthentication.Scheme);
            await HttpContext.SignInAsync(WebAuthentication.Scheme, new ClaimsPrincipal(identity), new AuthenticationProperties { IsPersistent = false });
            if (result.RoleType == 4)
                return RedirectToAction("Index", "Dashboard", new { area = "Admin" });
            if (!string.IsNullOrWhiteSpace(returnUrl) && Url.IsLocalUrl(returnUrl)) return LocalRedirect(returnUrl);
            return RedirectToAction("Index", "Home", new { area = "" });
        }
        catch (InvalidOperationException) { ModelState.AddModelError("", "Thông tin đăng nhập không hợp lệ hoặc tài khoản chưa hoạt động."); return View(request); }
    }
    [HttpGet] public IActionResult Register() => View();
    [HttpPost] public Task<IActionResult> RegisterCustomer([FromBody] RegisterCustomerRequestDto dto) => Execute(() => auth.RegisterAsync(dto));
    [HttpPost] public Task<IActionResult> RegisterShop([FromBody] RegisterAccountRequestDto dto) => Execute(() => auth.RegisterPartnerAsync(dto));
    [HttpPost] public Task<IActionResult> RegisterPartner([FromBody] RegisterAccountRequestDto dto) => Execute(() => auth.RegisterPartnerAsync(dto));
    [HttpPost] public Task<IActionResult> RegisterTechnician([FromBody] RegisterTechnicianRequestDto dto) => Execute(() => auth.RegisterAsync(dto));
    [HttpPost] public Task<IActionResult> ConfirmEmail([FromBody] VerifyEmailRequestDto dto) => Execute(() => auth.VerifyEmailAsync(dto));
    [HttpPost] public Task<IActionResult> Resend([FromBody] ResendOtpRequestDto dto) => Execute(() => auth.ResendOtpAsync(dto));
    private async Task<IActionResult> Execute(Func<Task> work)
    {
        if (!ModelState.IsValid) return BadRequest(new { message = "Kiểm tra dữ liệu nhập.", errors = ModelState.Where(x => x.Value?.Errors.Count > 0).ToDictionary(x => x.Key, x => x.Value!.Errors.Select(e => string.IsNullOrEmpty(e.ErrorMessage) ? "Giá trị không hợp lệ" : e.ErrorMessage)) });
        try { await work(); return Ok(new { message = "Thao tác thành công." }); }
        catch (InvalidOperationException ex) { return BadRequest(new { message = ex.Message }); }
        catch (Exception ex) { logger.LogError(ex, "Web account operation failed"); return StatusCode(500, new { message = "Không thể hoàn tất thao tác. Kiểm tra cấu hình email và thử lại." }); }
    }
    [HttpGet] public IActionResult Verify(string? email) { ViewBag.Email = email; return View(); }
    [HttpGet] public IActionResult Denied() => View();
    [Authorize(AuthenticationSchemes = WebAuthentication.Scheme)]
    [HttpPost] public async Task<IActionResult> Logout()
    { var token=User.FindFirstValue("fixnear_refresh"); if(token!=null) await auth.RevokeSessionAsync(token); await HttpContext.SignOutAsync(WebAuthentication.Scheme); return RedirectToAction("Index", "Home", new { area = "" }); }
    [Authorize(AuthenticationSchemes=WebAuthentication.Scheme),HttpPost]
    public async Task<IActionResult> LogoutAll(){await auth.RevokeAllSessionsAsync(int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!));await HttpContext.SignOutAsync(WebAuthentication.Scheme);return RedirectToAction("Login");}
    public static string RoleArea(int role) => role switch { 1 => "Customer", 2 => "Manager", 3 => "Technician", 4 => "Admin", _ => "" };
}
