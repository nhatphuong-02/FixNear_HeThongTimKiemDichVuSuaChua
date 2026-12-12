using System.Diagnostics;
using System.Text.Json;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Chatbot;
using FixNear.Features.Chatbot.DTOs;
using FixNear.Features.Chatbot.Interfaces;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Features.ServiceCatalog.Interfaces;
using FixNear.Features.Shops.DTOs;
using FixNear.Features.Shops.Interfaces;
using FixNear.Infrastructure.AI;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Chatbot.Services;

public sealed class ChatbotService(
    FixNearDbContext db,
    GeminiClient gemini,
    IServiceService services,
    IShopService shops,
    IChatbotLookupService lookup) : IChatbotService
{
    private const int MaxMessages = 200;
    private static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web);

    // =========================================================
    // QUẢN LÝ HỘI THOẠI - MỌI TRUY VẤN ĐỀU RÀNG BUỘC USER ID
    // =========================================================
    private async Task<AiConversation> OwnedAsync(int userId, int id, CancellationToken ct)
    {
        return await db.AiConversation.SingleOrDefaultAsync(c => c.AiConversationId == id && c.UserId == userId, ct)
            ?? throw new KeyNotFoundException("Không tìm thấy cuộc trò chuyện.");
    }

    private static AiConversationDto Map(AiConversation c) => new()
    {
        AiConversationId = c.AiConversationId, Title = c.Title,
        CreatedAt = c.CreatedAt, UpdatedAt = c.UpdatedAt
    };

    private static AiMessageDto Map(AiMessage m) => new()
    {
        AiMessageId = m.AiMessageId, Role = m.Role, Content = m.Content, CreatedAt = m.CreatedAt,
        Result = m.ResultJson == null ? null : JsonSerializer.Deserialize<ChatbotMessageResponseDto>(m.ResultJson, JsonOptions)
    };

    public async Task<AiConversationDto> CreateAsync(int userId, ChatbotConversationInput input, CancellationToken ct)
    {
        if (await db.AiConversation.CountAsync(c => c.UserId == userId, ct) >= 50)
            throw new ChatbotConflictException("Tối đa 50 cuộc trò chuyện. Hãy xóa cuộc trò chuyện không cần thiết.");
        var now = DateTime.UtcNow;
        var c = new AiConversation
        {
            UserId = userId, Title = string.IsNullOrWhiteSpace(input.Title) ? "Cuộc trò chuyện mới" : input.Title.Trim(),
            CreatedAt = now, UpdatedAt = now
        };
        db.AiConversation.Add(c);
        await db.SaveChangesAsync(ct);
        return Map(c);
    }

    public async Task<List<AiConversationDto>> ListAsync(int userId, int page, CancellationToken ct)
    {
        var rows = await db.AiConversation.AsNoTracking().Where(c => c.UserId == userId)
            .OrderByDescending(c => c.UpdatedAt).ThenByDescending(c => c.AiConversationId)
            .Skip((page - 1) * 20).Take(20).ToListAsync(ct);
        return rows.Select(Map).ToList();
    }

    public async Task<AiConversationDto> DetailAsync(int userId, int id, CancellationToken ct) =>
        Map(await OwnedAsync(userId, id, ct));

    public async Task<List<AiMessageDto>> MessagesAsync(int userId, int id, int? beforeId, CancellationToken ct)
    {
        await OwnedAsync(userId, id, ct);
        // Lấy 30 tin gần nhất rồi đảo lại thứ tự thời gian; beforeId để đọc trang cũ.
        var rows = await db.AiMessage.AsNoTracking().Where(m => m.AiConversationId == id &&
            (!beforeId.HasValue || m.AiMessageId < beforeId.Value))
            .OrderByDescending(m => m.AiMessageId).Take(30).ToListAsync(ct);
        rows.Reverse();
        return rows.Select(Map).ToList();
    }

    public async Task RenameAsync(int userId, int id, ChatbotRenameInput input, CancellationToken ct)
    {
        var c = await OwnedAsync(userId, id, ct);
        if (string.IsNullOrWhiteSpace(input.Title)) throw new ArgumentException("Tiêu đề không hợp lệ.");
        c.Title = input.Title.Trim();
        c.UpdatedAt = DateTime.UtcNow;
        c.Revision++;
        await db.SaveChangesAsync(ct);
    }

    public async Task DeleteAsync(int userId, int id, CancellationToken ct)
    {
        var c = await OwnedAsync(userId, id, ct);
        // FK cascade xóa tin nhắn và nhật ký công cụ của hội thoại.
        db.AiConversation.Remove(c);
        await db.SaveChangesAsync(ct);
    }

    // =========================================================
    // XỬ LÝ TIN NHẮN - KHÔNG GIỮ TRANSACTION KHI GỌI GEMINI
    // =========================================================
    public async Task<ChatbotTurnDto> SendAsync(int userId, int id, ChatbotMessageRequestDto input, CancellationToken ct)
    {
        var c = await OwnedAsync(userId, id, ct);
        var message = input.Message.Trim();
        if (message.Length < 2) throw new ArgumentException("Hãy nhập nội dung cần hỗ trợ.");
        if (input.FindNearby && (!input.Latitude.HasValue || !input.Longitude.HasValue ||
            !double.IsFinite(input.Latitude.Value) || !double.IsFinite(input.Longitude.Value) ||
            !double.IsFinite(input.RadiusKm) || input.Latitude.Value is < -90 or > 90 ||
            input.Longitude.Value is < -180 or > 180 || input.RadiusKm is < 0.1 or > 100))
            throw new ArgumentException("Cần tọa độ hợp lệ và bán kính từ 0.1 đến 100 km.");

        if (await db.AiMessage.CountAsync(m => m.AiConversationId == id, ct) > MaxMessages - 2)
            throw new ChatbotConflictException("Hội thoại đã đạt giới hạn 200 tin. Hãy tạo hội thoại mới.");
        var history = await db.AiMessage.AsNoTracking().Where(m => m.AiConversationId == id)
            .OrderByDescending(m => m.AiMessageId).Take(8).ToListAsync(ct);
        history.Reverse();

        var role = await db.User.AsNoTracking()
            .Where(u => u.UserId == userId && u.Status == (int)UserStatus.Active)
            .Select(u => u.RoleType).SingleAsync(ct);
        if (role != (int)RoleType.Customer && input.FindNearby)
            throw new ArgumentException("Tìm cửa hàng theo GPS dành cho khách hàng.");

        var lookupType = ChatbotLookupIntent.Resolve(input.LookupType, message, input.LookupId, role);
        int? contextualId = null;
        if (role == (int)RoleType.Customer && lookupType == null && !input.FindNearby &&
            (string.IsNullOrWhiteSpace(input.LookupType) || input.LookupType.Trim().Equals("auto", StringComparison.OrdinalIgnoreCase)) &&
            ChatbotLookupIntent.IsFollowUp(message))
        {
            // Chỉ sử dụng kết quả của lượt ngay trước, và vẫn kiểm tra quyền lại trong LookupAsync.
            var previous = history.LastOrDefault();
            if (previous != null && IsLookupResult(previous.ResultJson))
            {
                var prior = Map(previous).Result;
                lookupType = prior?.LookupType;
                contextualId = prior?.LookupId ?? (prior?.Records.Count == 1 ? prior.Records[0].Id : null);
            }
        }
        var logs = new List<AiToolExecution>();
        ChatbotMessageResponseDto result;
        if (lookupType != null)
        {
            if (input.FindNearby)
                throw new ArgumentException("Hãy tách tra cứu hồ sơ và tìm cửa hàng thành hai lượt.");

            // Tra cứu riêng tư hoàn toàn tại BE, không gọi Gemini kể cả UseAi=true.
            var timer = Stopwatch.StartNew();
            var lookupId = input.LookupId ?? ChatbotLookupIntent.ExtractId(message) ?? contextualId;
            result = await lookup.LookupAsync(userId, lookupType, lookupId, input, ct);
            logs.Add(Log("Lookup:" + lookupType, "success", timer));
        }
        else
        {
            if (input.ShopId.HasValue || input.From.HasValue || input.To.HasValue)
                throw new ArgumentException("Hãy chọn loại tra cứu trước khi sử dụng bộ lọc.");

            // Không đưa câu hỏi và kết quả tra cứu trước đó vào ngữ cảnh tư vấn AI.
            // Chỉ giữ những lượt sau kết quả tra cứu gần nhất (lịch sử đã sắp xếp tăng dần).
            var lastLookup = history.FindLastIndex(m => IsLookupResult(m.ResultJson));
            if (lastLookup >= 0) history = history.Skip(lastLookup + 1).ToList();
            if (role == (int)RoleType.Customer)
            {
                result = await ConsultAsync(input, message, history, logs, ct);
            }
            else if (role == (int)RoleType.Technician &&
                     string.Equals(input.LookupType?.Trim(), "none", StringComparison.OrdinalIgnoreCase))
            {
                // Chỉ tư vấn kỹ thuật khi KTV chọn rõ chế độ tư vấn. Không gửi hồ sơ hoặc lịch sử vận hành.
                result = await ConsultAsync(input, message, new List<AiMessage>(), logs, ct, true);
                result.AssistantRole = "technician";
            }
            else
            {
                result = new ChatbotMessageResponseDto
                {
                    Reply = "Hãy chọn nội dung tra cứu phù hợp với vai trò của bạn. " +
                        "Trợ lý vận hành chỉ đọc dữ liệu trong phạm vi quyền, không thay đổi hồ sơ.",
                    AssistantRole = role == 2 ? "management" : role == 3 ? "technician" : "admin"
                };
            }
        }

        return await SaveTurnAsync(c, message, result, logs, ct, role != (int)RoleType.Customer);
    }

    // =========================================================
    // TƯ VẤN VÀ TÌM SHOP CÔNG KHAI - GIỮ NGUYÊN NGHIỆP VỤ V18
    // =========================================================
    private async Task<ChatbotMessageResponseDto> ConsultAsync(
        ChatbotMessageRequestDto input, string message, List<AiMessage> history,
        List<AiToolExecution> logs, CancellationToken ct, bool technician = false)
    {
        // Danh mục công khai, không gửi GPS, UserId hoặc hồ sơ riêng tư cho Gemini.
        var catalog = (await services.GetServicesAsync()).OrderBy(s => s.ServiceId).ToList();
        if (input.ServiceId.HasValue && !catalog.Any(s => s.ServiceId == input.ServiceId.Value))
            throw new ArgumentException("Dịch vụ đã chọn không tồn tại hoặc ngừng hoạt động.");
        var result = new ChatbotMessageResponseDto();
        if (input.UseAi)
        {
            var timer = Stopwatch.StartNew();
            var text = await gemini.GenerateJsonAsync(ChatbotPromptBuilder.Build(message, history, catalog.Take(80).ToList(), technician), ct);
            if (TryReadAi(text, catalog.Take(80).ToList(), result)) result.Source = "ai";
            logs.Add(Log("Gemini", result.Source == "ai" ? "success" : "fallback", timer));
        }

        if (result.Source != "ai")
        {
            // Fallback ưu tiên câu hiện tại. Nếu quá ngắn, dùng thêm mô tả trước đó.
            var timer = Stopwatch.StartNew();
            var query = message.Length < 50
                ? string.Join(" ", history.Where(m => m.Role == (int)AiMessageRole.User).TakeLast(2).Select(m => m.Content).Append(message))
                : message;
            if (query.Length > 300) query = query[^300..];
            var local = await services.SuggestAsync(new ServiceSuggestionRequestDto { Query = query, UseAi = false }, ct);
            var ids = local.Suggestions.Select(s => s.ServiceId).ToList();
            result.Suggestions = ids.Select(id => catalog.FirstOrDefault(s => s.ServiceId == id)).OfType<ServiceResponseDto>().ToList();
            result.Reply = result.Suggestions.Count == 0
                ? "Bạn mô tả thêm loại thiết bị, triệu chứng và thời điểm xảy ra lỗi nhé. Có thể dùng mục Dịch vụ để tìm kiếm thủ công."
                : "Mình tìm được một số dịch vụ có thể phù hợp bên dưới. Bạn mô tả thêm triệu chứng để chọn đúng dịch vụ; kỹ thuật viên cần kiểm tra thực tế.";
            if (input.UseAi) result.Reply = "Gemini chưa trả được kết quả; đang dùng gợi ý thông thường. " + result.Reply;
            logs.Add(Log("SuggestServices", "success", timer));
        }

        // Chỉ tra cứu vị trí khi được yêu cầu rõ ràng; không để AI tự quyết định.
        if (input.FindNearby)
        {
            result.NearbyServiceId = input.ServiceId ?? result.Suggestions.FirstOrDefault()?.ServiceId;
            result.RadiusKm = input.RadiusKm;
            if (!result.NearbyServiceId.HasValue)
            {
                result.NearbyMessage = "Hãy chọn dịch vụ trước khi tìm cửa hàng gần bạn.";
            }
            else
            {
                var timer = Stopwatch.StartNew();
                try
                {
                    var nearby = await shops.GetNearbyShopsByServiceAsync(result.NearbyServiceId.Value, new NearbyShopRequestDto
                    {
                        Latitude = input.Latitude!.Value, Longitude = input.Longitude!.Value, RadiusKm = input.RadiusKm
                    });
                    result.NearbyShops = nearby.OrderBy(s => s.DistanceKm).ThenBy(s => s.ShopId).Take(5).ToList();
                    result.NearbyMessage = result.NearbyShops.Count == 0
                        ? "Không có cửa hàng phù hợp trong bán kính đã chọn."
                        : "Tối đa 5 cửa hàng gần nhất; khoảng cách tính theo đường chim bay.";
                    logs.Add(Log("SearchNearbyShops", "success", timer));
                }
                catch (KeyNotFoundException)
                {
                    result.NearbyMessage = "Dịch vụ vừa ngừng hoạt động. Hãy chọn lại dịch vụ.";
                    logs.Add(Log("SearchNearbyShops", "unavailable", timer));
                }
            }
        }

        return result;
    }

    // Kết quả lookup được lưu ở assistantMessage.ResultJson, không có trong prompt Gemini.
    private static bool IsLookupResult(string? json)
    {
        if (string.IsNullOrEmpty(json)) return false;
        try
        {
            using var document = JsonDocument.Parse(json);
            return document.RootElement.TryGetProperty("source", out var source) && source.GetString() == "data";
        }
        catch (Exception ex) when (ex is JsonException or InvalidOperationException)
        {
            // Nếu không đọc được metadata, ưu tiên không gửi lịch sử đó đến AI.
            return true;
        }
    }

    private async Task<ChatbotTurnDto> SaveTurnAsync(AiConversation c, string message,
        ChatbotMessageResponseDto result, List<AiToolExecution> logs, CancellationToken ct, bool staff)
    {
        var id = c.AiConversationId;
        // Lưu cả cặp tin nhắn và nhật ký trong một transaction, chỉ khi hội thoại chưa thay đổi.
        var now = DateTime.UtcNow;
        c.UpdatedAt = now;
        c.Revision++;
        var userMessage = new AiMessage { AiConversationId = id, Role = (int)AiMessageRole.User, Content = message, CreatedAt = now };
        // Không lưu snapshot dữ liệu vận hành vào lịch sử: quyền shop có thể bị thu hồi.
        // Chỉ lưu dấu vết lượt tra cứu; response trực tiếp vẫn đầy đủ.
        var stored = staff && result.Source == "data"
            ? new ChatbotMessageResponseDto
            {
                Source = "data",
                Reply = "Đã tra cứu dữ liệu vận hành. Hãy tra cứu lại để kiểm tra quyền và trạng thái hiện tại.",
                LookupType = result.LookupType,
                LookupAsOfUtc = result.LookupAsOfUtc,
                AssistantRole = result.AssistantRole
            }
            : result;
        var assistant = new AiMessage
        {
            AiConversationId = id,
            Role = (int)AiMessageRole.Assistant,
            Content = stored.Reply,
            ResultJson = JsonSerializer.Serialize(stored, JsonOptions),
            CreatedAt = now
        };
        await using var transaction = await db.Database.BeginTransactionAsync(ct);
        // Kiểm tra Revision trước khi thêm tin để phát hiện cả trường hợp đã xóa hội thoại.
        await db.SaveChangesAsync(ct);
        db.AiMessage.Add(userMessage);
        await db.SaveChangesAsync(ct);
        db.AiMessage.Add(assistant);
        await db.SaveChangesAsync(ct);
        foreach (var log in logs)
        {
            log.AiMessageId = assistant.AiMessageId;
            db.AiToolExecution.Add(log);
        }
        await db.SaveChangesAsync(ct);
        await transaction.CommitAsync(ct);
        var response = Map(assistant);
        response.Content = result.Reply;
        response.Result = result;
        return new ChatbotTurnDto { UserMessage = Map(userMessage), AssistantMessage = response };
    }

    private static AiToolExecution Log(string name, string status, Stopwatch timer) => new()
    {
        ToolName = name, Status = status, DurationMs = (int)Math.Min(timer.ElapsedMilliseconds, int.MaxValue), CreatedAt = DateTime.UtcNow
    };

    // ID do model sinh chỉ là gợi ý, đối chiếu với danh mục thực tế trước khi trả về.
    private static bool TryReadAi(string? text, List<ServiceResponseDto> catalog, ChatbotMessageResponseDto result)
    {
        if (string.IsNullOrWhiteSpace(text)) return false;
        try
        {
            using var doc = JsonDocument.Parse(text);
            if (!doc.RootElement.TryGetProperty("reply", out var reply) || reply.ValueKind != JsonValueKind.String ||
                !doc.RootElement.TryGetProperty("serviceIds", out var ids) || ids.ValueKind != JsonValueKind.Array)
                return false;
            var content = reply.GetString()?.Trim();
            if (string.IsNullOrWhiteSpace(content) || content.Length > 4000) return false;
            var allowed = catalog.ToDictionary(s => s.ServiceId);
            result.Suggestions = ids.EnumerateArray().Where(v => v.ValueKind == JsonValueKind.Number && v.TryGetInt32(out _))
                .Select(v => v.GetInt32()).Where(allowed.ContainsKey).Distinct().Take(5).Select(v => allowed[v]).ToList();
            result.Reply = content;
            return true;
        }
        catch (Exception ex) when (ex is JsonException or InvalidOperationException) { return false; }
    }
}
