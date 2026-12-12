namespace FixNear.Features.Chatbot.DTOs;

public class ChatbotContextDto
{
    public string AssistantRole { get; set; } = string.Empty;

    public List<ChatbotShopOptionDto> Shops { get; set; } = new();

    public bool HasMore { get; set; }
}
