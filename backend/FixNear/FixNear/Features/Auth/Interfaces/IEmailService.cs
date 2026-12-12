namespace FixNear.Features.Auth.Interfaces
{
    public interface IEmailService
    {
        Task SendVerificationCodeAsync(string toEmail, string otp, CancellationToken cancellationToken = default);
        Task SendOwnerManagerActivationAsync(string toEmail, string otp, CancellationToken cancellationToken = default);
        Task SendManagerActivationAsync(string toEmail, string otp, CancellationToken cancellationToken = default);
        Task SendPartnerTransferAsync(string toEmail, string shopName, CancellationToken cancellationToken = default);
        Task SendTechnicianInvitationAsync(string toEmail, string shopName, string invitationUrl, DateTime expiresAt, CancellationToken cancellationToken = default);
    }
}
