using Microsoft.AspNetCore.RateLimiting;
using Microsoft.AspNetCore.Authorization;
using FixNear.Infrastructure.Security;
using FixNear.Features.Auth.DTOs;
using FixNear.Features.Auth.Interfaces;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Features.Auth.Controllers
{
    [ApiController]
    [Route("api/auth")]
    public class AuthController : ControllerBase
    {
        private readonly IAuthService _authService;
        public AuthController(IAuthService authService)
        { 
            _authService = authService;
        }

        [HttpPost("verify-email")]
        public async Task<IActionResult> VerifyEmail([FromBody] VerifyEmailRequestDto request)
        {
            try
            {
                await _authService.VerifyEmailAsync(request);

                return Ok(new { message = "Xác thực email thành công" });
            }
            catch(InvalidOperationException e)
            {
                return BadRequest(new { message = e.Message });
            }
        }

        [HttpPost("resend-otp")]
        public async Task<IActionResult> ResendOtp([FromBody] ResendOtpRequestDto request)
        {
            try
            {
                await _authService.ResendOtpAsync(request);

                return Ok(new {message = "Mã OTP mới đã được gửi đến email của bạn."});
            }
            catch (InvalidOperationException e)
            {
                return BadRequest(new {message = e.Message});
            }
        }

        [HttpPost("register/customer")]
        public async Task<IActionResult> Register([FromBody] RegisterCustomerRequestDto request)
        {
            try
            {
                await _authService.RegisterAsync(request);

                return Ok(new
                {
                    message = "Yêu cầu đăng ký đã được tiếp nhận. Vui lòng kiểm tra email để xác thực tài khoản."
                });
            }
            catch (InvalidOperationException e)
            {
                return BadRequest(new { message = e.Message });
            }
        }

        [HttpPost("register/partner")]
        [HttpPost("register/shop")]
        public async Task<IActionResult> RegisterShop([FromBody] RegisterAccountRequestDto request)
        {
            try
            {
                await _authService.RegisterPartnerAsync(request);

                return Ok(new
                {
                    message = "Vui lòng kiểm tra email để xác thực tài khoản đối tác"
                });
            }
            catch (InvalidOperationException e)
            {
                return BadRequest(new { message = e.Message });
            }
        }

        [HttpPost("register/technician")]
        public async Task<IActionResult> RegisterTechnician([FromBody] RegisterTechnicianRequestDto request)
        {
            try
            {
                await _authService.RegisterAsync(request);

                return Ok(new
                {
                    message = "Vui lòng kiểm tra email để xác thực tài khoản kỹ thuật viên"
                });
            }
            catch (InvalidOperationException e)
            {
                return BadRequest(new { message = e.Message });
            }        }

        [HttpPost("login")]
        [Microsoft.AspNetCore.Mvc.ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
        [Microsoft.AspNetCore.RateLimiting.EnableRateLimiting("session-refresh")]
        public async Task<IActionResult> Login(LoginRequestDto request)
        {
            try
            {
                var result = await _authService.LoginAsync(request);
                await _authService.IssueSessionAsync(result);

                return Ok(new
                {
                    message = "Đăng nhập thành công",
                    data = result
                });
            }
            catch (InvalidOperationException e)
            {
                return Unauthorized(new
                {
                    message = e.Message
                });
            }
        }
        [HttpPost("refresh"), ResponseCache(NoStore = true, Location = ResponseCacheLocation.None), EnableRateLimiting("session-refresh")]
        public async Task<IActionResult> Refresh(RefreshInput dto)
        {
            var data = await _authService.RotateSessionAsync(dto.RefreshToken);
            return data == null ? Unauthorized(new { message = "Phiên đăng nhập hết hạn hoặc đã bị thu hồi." }) : Ok(new { message = "Đã làm mới phiên", data });
        }

        [HttpPost("logout-all"), Authorize, ResponseCache(NoStore = true, Location = ResponseCacheLocation.None), EnableRateLimiting("session-refresh")]
        public async Task<IActionResult> LogoutAll()
        {
            await _authService.RevokeAllSessionsAsync(User.UserId());
            return NoContent();
        }

        [HttpPost("logout"), ResponseCache(NoStore = true, Location = ResponseCacheLocation.None), EnableRateLimiting("session-refresh")]
        public async Task<IActionResult> Logout(RefreshInput dto)
        {
            await _authService.RevokeSessionAsync(dto.RefreshToken);
            return NoContent();
        }
    }
}
