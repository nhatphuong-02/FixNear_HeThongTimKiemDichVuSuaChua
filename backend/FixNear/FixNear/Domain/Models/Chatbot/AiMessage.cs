namespace FixNear.Domain.Models.Chatbot;

public class AiMessage
{
    public int AiMessageId { get; set; }
    public int AiConversationId { get; set; }
    public int Role { get; set; }
    public string Content { get; set; } = string.Empty;
    public string? ResultJson { get; set; }
    public DateTime CreatedAt { get; set; }
}
