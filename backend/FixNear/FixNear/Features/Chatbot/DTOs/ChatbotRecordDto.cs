namespace FixNear.Features.Chatbot.DTOs;

// Dữ liệu tóm tắt lấy từ SQL Server, không phải nội dung do Gemini sinh.
// Các trường không áp dụng cho loại hồ sơ sẽ có giá trị null.
public class ChatbotRecordDto
{
    public int Id { get; set; }

    public int? ShopId { get; set; }

    public int? Count { get; set; }

    public int? WarrantyDays { get; set; }

    public int RepairRequestId { get; set; }

    public string Title { get; set; } = string.Empty;

    public string ShopName { get; set; } = string.Empty;

    public int? Status { get; set; }

    public string StatusLabel { get; set; } = string.Empty;

    public decimal? Amount { get; set; }

    public decimal? TravelFee { get; set; }

    public decimal? PlatformFee { get; set; }

    public DateTime? CreatedAt { get; set; }

    public DateTime? StartTime { get; set; }

    public DateTime? EndTime { get; set; }

    public DateTime? ConfirmedAt { get; set; }

    public DateTime? ValidUntil { get; set; }

    public DateOnly? WarrantyStartDate { get; set; }

    public DateOnly? WarrantyEndDate { get; set; }

    public bool? IsActive { get; set; }

    public string? Terms { get; set; }

    public int? WarrantyRequestId { get; set; }

    public string Target { get; set; } = string.Empty;

    public int TargetId { get; set; }

    // Đường dẫn nội bộ của Web MVC hiện tại, không lấy từ AI hoặc dữ liệu người dùng.
    public string WebPath { get; set; } = string.Empty;
}
