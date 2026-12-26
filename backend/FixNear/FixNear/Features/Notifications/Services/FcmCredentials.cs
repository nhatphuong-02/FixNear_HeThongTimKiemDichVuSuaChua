using System.Text.Json;

namespace FixNear.Features.Notifications.Services;

public sealed record FcmCredentials(string ProjectId, string ClientEmail, string PrivateKey)
{
    // Tệp service account chỉ nằm ở backend, tuyệt đối không đưa vào APK.
    public static FcmCredentials Load(IConfiguration config)
    {
        var path = config["Push:ServiceAccountPath"];
        if (!string.IsNullOrWhiteSpace(path))
        {
            using var json = JsonDocument.Parse(File.ReadAllText(path));
            var root = json.RootElement;
            return new(root.GetProperty("project_id").GetString()!, root.GetProperty("client_email").GetString()!, root.GetProperty("private_key").GetString()!);
        }
        return new(config["Push:ProjectId"] ?? throw new InvalidOperationException("Push project missing"),
            config["Push:ClientEmail"] ?? throw new InvalidOperationException("Push credentials missing"),
            config["Push:PrivateKey"] ?? throw new InvalidOperationException("Push credentials missing"));
    }
}
