using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Notifications.Services;

public sealed class FcmPushWorker(
    IServiceScopeFactory scopes,
    IHttpClientFactory clients,
    IConfiguration config,
    ILogger<FcmPushWorker> log) : BackgroundService
{
    // Lưu access token để tái sử dụng khi gửi thông báo qua FCM.
    private string? accessToken;
    private DateTime tokenExpires;

    // =========================================================
    // TIẾN TRÌNH XỬ LÝ THÔNG BÁO NỀN
    // =========================================================

    protected override async Task ExecuteAsync(CancellationToken stop)
    {
        // Kiểm tra chức năng Push Notification đã được bật hay chưa.
        if (!config.GetValue<bool>("Push:Enabled"))
        {
            log.LogInformation(
                "FCM disabled; enable Push:Enabled after configuring credentials.");

            return;
        }

        // Liên tục xử lý hàng đợi thông báo cho đến khi ứng dụng dừng.
        while (!stop.IsCancellationRequested)
        {
            try
            {
                await Drain(stop);
            }
            catch (OperationCanceledException)
                when (stop.IsCancellationRequested)
            {
                break;
            }
            catch (Exception ex)
            {
                // Chỉ ghi loại ngoại lệ, tránh ghi thông tin nhạy cảm vào log.
                log.LogWarning(
                    "Push delivery loop failed: {Type}",
                    ex.GetType().Name);
            }

            // Kiểm tra hàng đợi thông báo sau mỗi 5 giây.
            await Task.Delay(TimeSpan.FromSeconds(5), stop);
        }
    }

    // =========================================================
    // MÃ HÓA BASE64URL
    // =========================================================

    // Chuyển dữ liệu sang định dạng Base64Url để sử dụng trong JWT.
    private static string B64(byte[] b)
        => Convert.ToBase64String(b)
            .TrimEnd('=')
            .Replace('+', '-')
            .Replace('/', '_');

    // =========================================================
    // XÁC THỰC OAUTH 2.0 VỚI GOOGLE
    // =========================================================

    // Lấy access token để gửi thông báo qua Firebase Cloud Messaging.
    private async Task<string> OAuth(CancellationToken ct)
    {
        // Tái sử dụng token nếu thời hạn còn lại lớn hơn 2 phút.
        if (accessToken != null &&
            tokenExpires > DateTime.UtcNow.AddMinutes(2))
        {
            return accessToken;
        }

        // Đọc thông tin xác thực của Firebase Service Account.
        // Private Key cần được lưu trong cấu hình bảo mật,
        // không đưa trực tiếp vào mã nguồn.
        var email = config["Push:ClientEmail"]
            ?? throw new InvalidOperationException(
                "Push credentials missing");

        var pem = config["Push:PrivateKey"]
            ?? throw new InvalidOperationException(
                "Push credentials missing");

        var now = DateTimeOffset.UtcNow.ToUnixTimeSeconds();

        // Tạo JWT Header với thuật toán ký RS256.
        var header = B64(
            Encoding.UTF8.GetBytes(
                "{\"alg\":\"RS256\",\"typ\":\"JWT\"}"));

        // Tạo JWT Payload với quyền gửi thông báo Firebase.
        // JWT assertion có thời hạn 3600 giây (1 giờ).
        var payload = B64(
            JsonSerializer.SerializeToUtf8Bytes(new
            {
                iss = email,
                scope = "https://www.googleapis.com/auth/firebase.messaging",
                aud = "https://oauth2.googleapis.com/token",
                iat = now,
                exp = now + 3600
            }));

        var input = header + "." + payload;

        // Sử dụng RSA Private Key để ký JWT.
        using var rsa = RSA.Create();

        // Khôi phục ký tự xuống dòng nếu Private Key
        // được lưu dưới dạng chuỗi chứa ký tự \n.
        rsa.ImportFromPem(pem.Replace("\\n", "\n"));

        var assertion = input + "." + B64(
            rsa.SignData(
                Encoding.ASCII.GetBytes(input),
                HashAlgorithmName.SHA256,
                RSASignaturePadding.Pkcs1));

        // Chuẩn bị dữ liệu yêu cầu cấp OAuth access token.
        using var content = new FormUrlEncodedContent(
            new Dictionary<string, string>
            {
                {
                    "grant_type",
                    "urn:ietf:params:oauth:grant-type:jwt-bearer"
                },
                {
                    "assertion",
                    assertion
                }
            });

        // Gửi JWT assertion đến Google OAuth Server.
        using var response = await clients
            .CreateClient("fcm")
            .PostAsync(
                "https://oauth2.googleapis.com/token",
                content,
                ct);

        // Phát sinh ngoại lệ nếu yêu cầu xác thực thất bại.
        response.EnsureSuccessStatusCode();

        using var json = JsonDocument.Parse(
            await response.Content.ReadAsStringAsync(ct));

        // Lưu access token và thời điểm hết hạn để tái sử dụng.
        accessToken = json.RootElement
            .GetProperty("access_token")
            .GetString()!;

        tokenExpires = DateTime.UtcNow.AddSeconds(
            json.RootElement
                .GetProperty("expires_in")
                .GetInt32());

        return accessToken;
    }

    // =========================================================
    // XỬ LÝ HÀNG ĐỢI PUSH NOTIFICATION
    // =========================================================

    private async Task Drain(CancellationToken ct)
    {
        // Tạo DI Scope riêng để sử dụng DbContext trong BackgroundService.
        using var scope = scopes.CreateScope();

        var db = scope.ServiceProvider
            .GetRequiredService<FixNearDbContext>();

        var now = DateTime.UtcNow;

        // Quy ước trạng thái gửi thông báo:
        // 0: Chờ gửi hoặc chờ thử lại.
        // 1: Gửi thành công.
        // 2: Kết thúc xử lý nhưng không gửi thành công.
        // 3: Đang được Worker xử lý (đã cấp Lease).

        // Lấy tối đa 20 thông báo đã đến thời điểm xử lý.
        // Bao gồm thông báo đang chờ và thông báo có Lease đã hết hạn.
        var candidates = await db.PushDeliveries
            .AsNoTracking()
            .Where(d =>
                (d.State == 0 || d.State == 3) &&
                d.NextAttemptAt <= now)
            .OrderBy(d => d.Id)
            .Take(20)
            .Select(d => d.Id)
            .ToListAsync(ct);

        if (candidates.Count == 0)
            return;

        // Lấy Firebase Project ID từ cấu hình.
        var project = config["Push:ProjectId"]
            ?? throw new InvalidOperationException(
                "Push project missing");

        // Kiểm tra Project ID trước khi đưa vào URL của Firebase API.
        if (project.Length > 100 ||
            project.Any(c =>
                !char.IsAsciiLetterOrDigit(c) &&
                c != '-' &&
                c != '_'))
        {
            throw new InvalidOperationException("Invalid project id");
        }

        // Lấy access token để xác thực các yêu cầu gửi thông báo.
        var bearer = await OAuth(ct);

        foreach (var id in candidates)
        {
            // Tạo Lease riêng cho mỗi lần xử lý thông báo.
            var lease = Guid.NewGuid();

            now = DateTime.UtcNow;

            // =================================================
            // CẤP QUYỀN XỬ LÝ THÔNG BÁO (LEASE)
            // =================================================

            // Cập nhật trực tiếp trong database để hạn chế việc
            // nhiều Worker xử lý cùng một thông báo đồng thời.
            // Lease có thời hạn 2 phút.
            if (await db.PushDeliveries
                    .Where(d =>
                        d.Id == id &&
                        (d.State == 0 || d.State == 3) &&
                        d.NextAttemptAt <= now)
                    .ExecuteUpdateAsync(
                        s => s
                            .SetProperty(d => d.State, 3)
                            .SetProperty(d => d.LeaseId, lease)
                            .SetProperty(
                                d => d.NextAttemptAt,
                                now.AddMinutes(2)),
                        ct) == 0)
            {
                // Bỏ qua nếu thông báo đã được Worker khác tiếp nhận
                // hoặc không còn đủ điều kiện xử lý.
                continue;
            }

            // Lấy thông tin bản ghi gửi thông báo.
            var row = await db.PushDeliveries
                .AsNoTracking()
                .SingleAsync(d => d.Id == id, ct);

            // =================================================
            // KIỂM TRA THIẾT BỊ NHẬN THÔNG BÁO
            // =================================================

            // Chỉ gửi thông báo đến thiết bị:
            // - Thuộc đúng người dùng.
            // - Đang được kích hoạt.
            // - Tài khoản người dùng vẫn đang hoạt động.
            var device = await db.PushDevices
                .AsNoTracking()
                .SingleOrDefaultAsync(d =>
                    d.Id == row.DeviceId &&
                    d.UserId == row.UserId &&
                    d.IsActive &&
                    db.User.Any(u =>
                        u.UserId == d.UserId &&
                        u.Status == 1),
                    ct);

            // Mặc định kết thúc xử lý nếu thông báo
            // không còn đủ điều kiện để gửi.
            int state = 2;

            // Tăng số lần thực hiện xử lý.
            var attempts = row.Attempts + 1;

            // Chỉ gửi các thông báo được tạo trong vòng 24 giờ gần nhất.
            var cutoff = DateTime.UtcNow.AddDays(-1);

            // Kiểm tra thiết bị hợp lệ và thông báo chưa được đọc.
            if (device != null &&
                await db.UserNotification.AnyAsync(n =>
                    n.UserNotificationId == row.UserNotificationId &&
                    n.UserId == row.UserId &&
                    !n.IsRead &&
                    n.CreatedAt >= cutoff,
                    ct))
            {
                // =============================================
                // GỬI THÔNG BÁO QUA FIREBASE CLOUD MESSAGING
                // =============================================

                try
                {
                    using var request = new HttpRequestMessage(
                        HttpMethod.Post,
                        $"https://fcm.googleapis.com/v1/projects/{project}/messages:send");

                    // Đính kèm OAuth access token vào HTTP Header.
                    request.Headers.Authorization =
                        new AuthenticationHeaderValue("Bearer", bearer);

                    // Nội dung Push Notification chỉ chứa thông báo chung.
                    // Không đưa dữ liệu nghiệp vụ nhạy cảm lên màn hình khóa.
                    request.Content = JsonContent.Create(new
                    {
                        message = new
                        {
                            token = device.Token,

                            notification = new
                            {
                                title = "FixNear",
                                body = "Bạn có thông báo mới."
                            }
                        }
                    });

                    using var response = await clients
                        .CreateClient("fcm")
                        .SendAsync(request, ct);

                    if (response.IsSuccessStatusCode)
                    {
                        // Firebase đã tiếp nhận yêu cầu gửi thành công.
                        state = 1;
                    }
                    else
                    {
                        var body = await response.Content
                            .ReadAsStringAsync(ct);

                        // =====================================
                        // XỬ LÝ TOKEN THIẾT BỊ KHÔNG CÒN HỢP LỆ
                        // =====================================

                        if (body.Contains(
                                "\"UNREGISTERED\"",
                                StringComparison.Ordinal))
                        {
                            // Vô hiệu hóa thiết bị nếu Firebase xác nhận
                            // Registration Token không còn được đăng ký.
                            //
                            // Kiểm tra TokenHash để tránh vô hiệu hóa
                            // nhầm token mới vừa được cập nhật.
                            await db.PushDevices
                                .Where(d =>
                                    d.Id == device.Id &&
                                    d.UserId == row.UserId &&
                                    d.TokenHash == device.TokenHash)
                                .ExecuteUpdateAsync(
                                    s => s.SetProperty(
                                        d => d.IsActive,
                                        false),
                                    ct);
                        }
                        else if (attempts < 6)
                        {
                            // Đưa thông báo trở lại hàng đợi
                            // nếu chưa đạt giới hạn 6 lần xử lý.
                            state = 0;
                        }
                    }
                }
                catch (HttpRequestException)
                {
                    // Thử lại khi xảy ra lỗi kết nối HTTP.
                    if (attempts < 6)
                        state = 0;
                }
                catch (TaskCanceledException)
                    when (!ct.IsCancellationRequested)
                {
                    // Thử lại khi yêu cầu gửi bị timeout,
                    // nhưng Worker không có yêu cầu dừng.
                    if (attempts < 6)
                        state = 0;
                }
            }

            // =================================================
            // TÍNH THỜI GIAN THỬ LẠI
            // =================================================

            // Áp dụng Exponential Backoff:
            // Thời gian chờ tăng theo số lần xử lý thất bại.
            // Công thức: 30 * 2^attempts giây.
            // Thời gian chờ tối đa là 3600 giây (1 giờ).
            var next = DateTime.UtcNow.AddSeconds(
                Math.Min(
                    3600,
                    30 * Math.Pow(2, attempts)));

            // =================================================
            // CẬP NHẬT KẾT QUẢ XỬ LÝ
            // =================================================

            // Chỉ cập nhật nếu bản ghi vẫn thuộc Lease hiện tại,
            // tránh ghi đè kết quả xử lý của Worker khác.
            await db.PushDeliveries
                .Where(d =>
                    d.Id == id &&
                    d.LeaseId == lease)
                .ExecuteUpdateAsync(
                    s => s
                        .SetProperty(d => d.State, state)
                        .SetProperty(d => d.Attempts, attempts)
                        .SetProperty(d => d.LeaseId, (Guid?)null)
                        .SetProperty(d => d.NextAttemptAt, next),
                    ct);
        }
    }
}