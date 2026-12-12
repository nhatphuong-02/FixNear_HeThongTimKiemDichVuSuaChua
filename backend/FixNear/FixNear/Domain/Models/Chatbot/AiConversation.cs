namespace FixNear.Domain.Models.Chatbot;

public class AiConversation
{
    public int AiConversationId { get; set; }
    public int UserId { get; set; }
    public string Title { get; set; } = string.Empty;
    public DateTime CreatedAt { get; set; }
    public DateTime UpdatedAt { get; set; }

    // Chống ghi đè khi hai lượt chat được gửi đồng thời.
    public int Revision { get; set; }
}
