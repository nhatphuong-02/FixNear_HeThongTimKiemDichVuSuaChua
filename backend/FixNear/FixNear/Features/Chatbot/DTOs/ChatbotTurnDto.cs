using System.ComponentModel.DataAnnotations;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Features.Shops.DTOs;

namespace FixNear.Features.Chatbot.DTOs;

public class ChatbotTurnDto
{
    public AiMessageDto UserMessage { get; set; } = new();
    public AiMessageDto AssistantMessage { get; set; } = new();
}
