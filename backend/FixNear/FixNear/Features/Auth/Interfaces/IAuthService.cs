using FixNear.Features.Auth.DTOs;

namespace FixNear.Features.Auth.Interfaces
{
    public interface IAuthService
    {
        Task RegisterAsync(RegisterCustomerRequestDto request);
        Task RegisterAsync(RegisterShopRequestDto request);
        Task RegisterPartnerAsync(RegisterAccountRequestDto request);
        Task RegisterAsync(RegisterTechnicianRequestDto request);
        Task VerifyEmailAsync(VerifyEmailRequestDto request);
        Task ResendOtpAsync(ResendOtpRequestDto request);
        Task<LoginResponseDto> LoginAsync(LoginRequestDto request);
        Task IssueSessionAsync(LoginResponseDto result);
        Task<LoginResponseDto?> RotateSessionAsync(string token);
        Task RevokeAllSessionsAsync(int userId);
        Task RevokeSessionAsync(string token);
    }
}
