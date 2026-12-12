using FixNear.Features.Chatbot.DTOs;

namespace FixNear.Features.Chatbot.Interfaces;

public interface IChatbotLookupService
{
    Task<ChatbotContextDto> ContextAsync(int userId, string? keyword, CancellationToken ct);

    Task<ChatbotMessageResponseDto> LookupAsync(
        int userId, string lookupType, int? lookupId, ChatbotMessageRequestDto input, CancellationToken ct);
}
