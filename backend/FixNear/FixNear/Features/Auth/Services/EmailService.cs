using FixNear.Features.Auth.Configurations;
using FixNear.Features.Auth.Interfaces;
using MailKit;
using MailKit.Net.Smtp;
using MailKit.Security;
using Microsoft.Extensions.Options;
using MimeKit;
using System.Net;

namespace FixNear.Features.Auth.Services;

public class EmailService : IEmailService
{
    private readonly EmailSettings _settings;
    private readonly ILogger<EmailService> _logger;

    public EmailService(IOptions<EmailSettings> options, ILogger<EmailService> logger)
    {
        _settings = options.Value;
        _logger = logger;
    }

    public async Task SendPartnerTransferAsync(string toEmail,string shopName,CancellationToken cancellationToken=default)
    {
        var message=new MimeMessage();
        message.From.Add(new MailboxAddress(_settings.SenderName,_settings.SenderEmail));
        message.To.Add(MailboxAddress.Parse(toEmail));
        message.Subject="FixNear - Yêu cầu chuyển nhượng cửa hàng";
        message.Body=new TextPart("plain"){Text=$"Bạn có yêu cầu chuyển nhượng cửa hàng {shopName}. Hãy đăng nhập hoặc đăng ký tài khoản Đối tác FixNear bằng đúng email này rồi vào danh sách yêu cầu để xác nhận. Không chia sẻ mã OTP hay mật khẩu."};
        await DeliverAsync(message, "partner-transfer", cancellationToken);
    }

    public Task SendOwnerManagerActivationAsync(string toEmail, string otp, CancellationToken cancellationToken = default)
        => SendManagerCodeAsync(toEmail, $"Mã xác nhận tạo tài khoản quản lý: {otp}\nMã có hiệu lực 5 phút. Nhập mã trong hộp thoại tại trang Tài khoản quản lý của FixNear, sau đó đặt mật khẩu cho quản lý. Không chia sẻ mã này cho người khác.", cancellationToken);

    public Task SendManagerActivationAsync(string toEmail, string otp, CancellationToken cancellationToken = default)
        => SendManagerCodeAsync(toEmail, $"Mã kích hoạt quản lý: {otp}\nMã có hiệu lực 5 phút. Nhập mã và đặt mật khẩu theo hướng dẫn của ứng dụng. Không chia sẻ mã cho người khác.", cancellationToken);

    private async Task SendManagerCodeAsync(string toEmail, string text, CancellationToken cancellationToken)
    {
        var message = new MimeMessage();
        // Gmail sends activation messages from the actual authenticated mailbox,
        // not an unverified alias. Keep all other mail templates unchanged.
        var gmail = string.Equals(_settings.SmtpServer?.Trim(), "smtp.gmail.com", StringComparison.OrdinalIgnoreCase);
        var sender = gmail ? _settings.Username.Trim() : _settings.SenderEmail.Trim();
        var recipient = MailboxAddress.Parse(toEmail.Trim());
        message.From.Add(new MailboxAddress(_settings.SenderName, sender));
        message.To.Add(recipient);
        message.Subject = $"FixNear - Mã xác nhận tài khoản quản lý [{DateTime.UtcNow:yyyyMMdd-HHmmss} UTC]";
        if (string.Equals(sender, recipient.Address, StringComparison.OrdinalIgnoreCase))
            _logger.LogInformation("Manager activation is sent to the same mailbox as the sender; check All Mail and Sent Mail.");
        message.Body = new BodyBuilder { TextBody = text, HtmlBody = "<div style=\"font-family:Arial\"><h2>FixNear</h2><p>" + WebUtility.HtmlEncode(text).Replace("\n", "<br>") + "</p></div>" }.ToMessageBody();
        await DeliverAsync(message, "manager-activation", cancellationToken);
    }

    public async Task SendVerificationCodeAsync(
        string toEmail,
        string otp,
        CancellationToken cancellationToken = default)
    {
        var message = new MimeMessage();

        message.From.Add(new MailboxAddress(_settings.SenderName,_settings.SenderEmail));

        message.To.Add(MailboxAddress.Parse(toEmail));

        message.Subject = "FixNear - Xác thực địa chỉ Email";

        var bodyBuilder = new BodyBuilder
        {
            HtmlBody = $"""
                <div style="font-family: Arial, sans-serif;
                            max-width: 500px; margin: auto;">
                    <h2>Chào mừng bạn đến với FixNear!</h2>

                    <p>
                        Đây là mã xác thực email của bạn:
                    </p>

                    <h1 style="letter-spacing: 8px;
                               color: #2563eb;">
                        {otp}
                    </h1>

                    <p>
                        Mã xác thực có hiệu lực trong 5 phút.
                    </p>

                    <p>
                        Nếu bạn không thực hiện yêu cầu này,
                        vui lòng bỏ qua email.
                    </p>
                </div>
                """,

            TextBody = $"""
                Chào mừng bạn đến với FixNear!

                Mã xác thực email của bạn: {otp}

                Mã có hiệu lực trong 5 phút.
                Nếu bạn không thực hiện yêu cầu này,
                vui lòng bỏ qua email.
                """
        };

        message.Body = bodyBuilder.ToMessageBody();

        await DeliverAsync(message, "email-verification", cancellationToken);
    }

    //
    public async Task SendTechnicianInvitationAsync(string toEmail, string shopName, string invitationUrl, DateTime expiresAt, CancellationToken cancellationToken = default)
    {
        var safeShopName = WebUtility.HtmlEncode(shopName);
        var safeInvitationUrl = WebUtility.HtmlEncode(invitationUrl);

        var message = new MimeMessage();

        message.From.Add(new MailboxAddress(_settings.SenderName, _settings.SenderEmail));

        message.To.Add(MailboxAddress.Parse(toEmail));

        message.Subject = $"FixNear - Lời mời hợp tác từ {shopName}";

        var bodyBuilder = new BodyBuilder
        {
            HtmlBody = $"""
            <div style="font-family: Arial, sans-serif;
                        max-width: 550px; margin: auto;">
                <h2>Bạn nhận được lời mời hợp tác!</h2>

                <p>
                    Shop <strong>{safeShopName}</strong>
                    muốn mời bạn tham gia đội ngũ kỹ thuật viên.
                </p>

                <p>
                    Nhấn vào nút bên dưới để xem lời mời:
                </p>

                <a href="{safeInvitationUrl}"
                   style="display: inline-block;
                          padding: 12px 24px;
                          background-color: #2563eb;
                          color: white;
                          text-decoration: none;
                          border-radius: 6px;">
                    Xem lời mời
                </a>

                <p>
                    Lời mời có hiệu lực đến:
                    {expiresAt.ToUniversalTime():dd/MM/yyyy HH:mm} UTC.
                </p>

                <p>
                    Nếu bạn không mong đợi lời mời này,
                    vui lòng bỏ qua email.
                </p>
            </div>
            """,

            TextBody = $"""
            Bạn nhận được lời mời hợp tác từ Shop {shopName} trên FixNear.

            Truy cập liên kết sau để xem lời mời:
            {invitationUrl}

            Lời mời có hiệu lực đến:
            {expiresAt.ToUniversalTime():dd/MM/yyyy HH:mm} UTC.

            Nếu bạn không mong đợi lời mời này, vui lòng bỏ qua email.
            """
        };

        message.Body = bodyBuilder.ToMessageBody();

        await DeliverAsync(message, "technician-invitation", cancellationToken);
    }
    private async Task DeliverAsync(MimeMessage message, string purpose, CancellationToken cancellationToken)
    {
        if (string.IsNullOrWhiteSpace(_settings.SmtpServer) || string.IsNullOrWhiteSpace(_settings.Username) || string.IsNullOrWhiteSpace(_settings.Password))
            throw new InvalidOperationException("SMTP configuration is incomplete.");
        // Use a real sender domain for activation mail instead of a local machine name.
        var senderAddress = message.From.Mailboxes.FirstOrDefault()?.Address;
        var domain = senderAddress?.Split('@').LastOrDefault();
        message.MessageId = purpose == "manager-activation" && !string.IsNullOrWhiteSpace(domain)
            ? MimeKit.Utils.MimeUtils.GenerateMessageId(domain)
            : MimeKit.Utils.MimeUtils.GenerateMessageId();
        message.Date = DateTimeOffset.UtcNow;
        using var client = new SmtpClient { Timeout = 30000 };
        var stage = "connect";
        try
        {
            var host = _settings.SmtpServer.Trim();
            if (host.Equals("smtp.gmail.com", StringComparison.OrdinalIgnoreCase) && !string.Equals(_settings.SenderEmail?.Trim(), _settings.Username.Trim(), StringComparison.OrdinalIgnoreCase))
                _logger.LogWarning("Gmail SMTP SenderEmail differs from Username; manager activation uses the authenticated mailbox. Verify configured aliases for other mail purposes.");
            await client.ConnectAsync(host, _settings.Port, _settings.Port == 465 ? SecureSocketOptions.SslOnConnect : SecureSocketOptions.StartTls, cancellationToken);
            stage = "authenticate";
            var password = host.Equals("smtp.gmail.com", StringComparison.OrdinalIgnoreCase)
                ? string.Concat(_settings.Password.Where(c => !char.IsWhiteSpace(c))) : _settings.Password;
            await client.AuthenticateAsync(_settings.Username.Trim(), password, cancellationToken);
            stage = "send";
            var response = await client.SendAsync(message, cancellationToken);
            if (response.AcceptedRecipients.Count == 0 || response.RejectedRecipients.Count > 0)
                throw new InvalidOperationException("SMTP did not accept every recipient.");
            _logger.LogInformation("SMTP accepted {Purpose}; MessageId={MessageId}; Accepted={Accepted}; Rejected={Rejected}; Response={Response}",
                purpose, message.MessageId, response.AcceptedRecipients.Count, response.RejectedRecipients.Count, response.ResponseText);
        }
        catch (Exception ex)
        {
            _logger.LogWarning("SMTP failed {Purpose} at {Stage}: {ErrorType}", purpose, stage, ex.GetType().Name);
            throw;
        }
        finally
        {
            if (client.IsConnected)
            {
                try { await client.DisconnectAsync(true, CancellationToken.None); }
                catch (Exception) { /* Do not report delivery failure after SMTP accepted the message. */ }
            }
        }
    }
}
