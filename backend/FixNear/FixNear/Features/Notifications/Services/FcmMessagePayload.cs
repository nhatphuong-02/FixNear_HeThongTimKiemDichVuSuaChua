using System.Globalization;

namespace FixNear.Features.Notifications.Services;

// Không gửi nội dung nghiệp vụ lên màn hình khóa. App tải hồ sơ qua API sau khi xác thực.
public static class FcmMessagePayload
{
    public static object Create(string token, int userId, int notificationId)
    {
        // Android SDK 26 dùng FID; giữ tương thích thiết bị web/Android cũ dùng registration token.
        var message = new Dictionary<string, object>
        {
            [token.StartsWith("fid:", StringComparison.Ordinal) ? "fid" : "token"] =
                token.StartsWith("fid:", StringComparison.Ordinal) ? token[4..] : token,
            ["notification"] = new { title = "FixNear", body = "Bạn có thông báo mới." },
            ["data"] = new Dictionary<string, string>
            {
                ["userId"] = userId.ToString(CultureInfo.InvariantCulture),
                ["notificationId"] = notificationId.ToString(CultureInfo.InvariantCulture)
            },
            ["android"] = new
            {
                priority = "high",
                notification = new
                {
                    channel_id = "fixnear_updates",
                    click_action = "com.example.fixnear.OPEN_NOTIFICATION",
                    tag = "fixnear_" + notificationId.ToString(CultureInfo.InvariantCulture)
                }
            }
        };
        if (token.StartsWith("fid:", StringComparison.Ordinal))
        {
            // Android mới tự hiển thị data message sau khi kiểm tra opt-in/tài khoản.
            // Tránh SDK tự đưa thông báo phiên cũ lên tray sau khi người dùng đã đăng xuất.
            message.Remove("notification");
            message["android"] = new { priority = "high" };
        }
        return new { message };
    }
}
