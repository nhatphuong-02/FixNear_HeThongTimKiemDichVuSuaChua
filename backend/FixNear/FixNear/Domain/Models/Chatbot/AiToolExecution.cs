namespace FixNear.Domain.Models.Chatbot;

// Chỉ lưu metadata xử lý, không lưu prompt, tọa độ hay thông tin xác thực.
public class AiToolExecution
{
    public int AiToolExecutionId { get; set; }
    public int AiMessageId { get; set; }
    public string ToolName { get; set; } = string.Empty;
    public string Status { get; set; } = string.Empty;
    public int DurationMs { get; set; }
    public DateTime CreatedAt { get; set; }
}
