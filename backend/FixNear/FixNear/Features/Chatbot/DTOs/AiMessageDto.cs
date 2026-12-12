using System.ComponentModel.DataAnnotations;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Features.Shops.DTOs;

namespace FixNear.Features.Chatbot.DTOs;

public class AiMessageDto
{
    public int AiMessageId { get; set; }
    public int Role { get; set; }
    public string Content { get; set; } = string.Empty;
    public DateTime CreatedAt { get; set; }
    public ChatbotMessageResponseDto? Result { get; set; }
}
