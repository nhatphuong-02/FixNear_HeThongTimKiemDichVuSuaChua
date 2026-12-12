using System.Net.Http.Json;
using System.Text.Json;
using FixNear.Infrastructure.Configurations;
using Microsoft.Extensions.Options;

namespace FixNear.Infrastructure.AI;

// Gateway dùng chung cho gợi ý dịch vụ và chatbot. Không ghi prompt hoặc API key.
public sealed class GeminiClient(
    HttpClient http,
    IOptions<AiSuggestionSettings> options,
    ILogger<GeminiClient> logger)
{
    // Trả JSON dạng text; caller phải kiểm tra schema và đối chiếu ID với DB.
    public async Task<string?> GenerateJsonAsync(object body, CancellationToken cancellationToken)
    {
        var settings = options.Value;
        var model = settings.Model?.Trim();
        if (!settings.Enabled || string.IsNullOrWhiteSpace(settings.ApiKey) ||
            string.IsNullOrWhiteSpace(model))
        {
            logger.LogInformation("Gemini disabled or missing configuration.");
            return null;
        }

        if (model.StartsWith("models/", StringComparison.Ordinal))
            model = model[7..];

        try
        {
            var endpoint = "https://generativelanguage.googleapis.com/v1beta/models/" +
                $"{Uri.EscapeDataString(model)}:generateContent";
            using var request = new HttpRequestMessage(HttpMethod.Post, endpoint);
            request.Headers.Add("x-goog-api-key", settings.ApiKey.Trim());
            request.Content = JsonContent.Create(body);
            using var response = await http.SendAsync(request, cancellationToken);
            if (!response.IsSuccessStatusCode)
            {
                logger.LogWarning("Gemini returned HTTP {StatusCode}.", (int)response.StatusCode);
                return null;
            }

            using var doc = JsonDocument.Parse(await response.Content.ReadAsStringAsync(cancellationToken));
            if (!doc.RootElement.TryGetProperty("candidates", out var candidates) ||
                candidates.ValueKind != JsonValueKind.Array)
                return null;

            foreach (var candidate in candidates.EnumerateArray())
            {
                if (!candidate.TryGetProperty("finishReason", out var reason) || reason.GetString() != "STOP")
                    continue;
                if (!candidate.TryGetProperty("content", out var content) ||
                    !content.TryGetProperty("parts", out var parts) || parts.ValueKind != JsonValueKind.Array)
                    continue;

                // Bỏ qua phần suy luận nội bộ; chỉ đọc kết quả hoàn chỉnh.
                var text = string.Concat(parts.EnumerateArray()
                    .Where(part => !part.TryGetProperty("thought", out var thought) || thought.ValueKind != JsonValueKind.True)
                    .Where(part => part.TryGetProperty("text", out var value) && value.ValueKind == JsonValueKind.String)
                    .Select(part => part.GetProperty("text").GetString()));
                if (!string.IsNullOrWhiteSpace(text))
                    return text;
            }
        }
        catch (OperationCanceledException) when (!cancellationToken.IsCancellationRequested)
        {
            logger.LogWarning("Gemini timed out.");
        }
        catch (Exception ex) when (ex is HttpRequestException or JsonException or InvalidOperationException or FormatException)
        {
            logger.LogWarning("Gemini unavailable. ErrorType={ErrorType}", ex.GetType().Name);
        }
        return null;
    }
}
