using FixNear.Features.Chatbot.DTOs;

namespace FixNear.Features.Chatbot.Interfaces;

public interface IChatbotService
{
    Task<AiConversationDto> CreateAsync(int userId, ChatbotConversationInput input, CancellationToken ct);
    Task<List<AiConversationDto>> ListAsync(int userId, int page, CancellationToken ct);
    Task<AiConversationDto> DetailAsync(int userId, int id, CancellationToken ct);
    Task<List<AiMessageDto>> MessagesAsync(int userId, int id, int? beforeId, CancellationToken ct);
    Task<ChatbotTurnDto> SendAsync(int userId, int id, ChatbotMessageRequestDto input, CancellationToken ct);
    Task RenameAsync(int userId, int id, ChatbotRenameInput input, CancellationToken ct);
    Task DeleteAsync(int userId, int id, CancellationToken ct);
}
