using System.ComponentModel.DataAnnotations;
using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Features.Shops.DTOs;

namespace FixNear.Features.Chatbot.DTOs;

public class ChatbotMessageResponseDto
{
    public string Reply { get; set; } = string.Empty;
    public string Source { get; set; } = "rules";
    public List<ServiceResponseDto> Suggestions { get; set; } = new();
    public List<NearbyShopResponseDto> NearbyShops { get; set; } = new();
    public int? NearbyServiceId { get; set; }
    public double? RadiusKm { get; set; }
    public string? NearbyMessage { get; set; }

    // Chỉ được điền khi Source = "data" (tra cứu hồ sơ tại BE).
    public string? LookupType { get; set; }

    public int? LookupId { get; set; }

    public List<ChatbotRecordDto> Records { get; set; } = new();

    // Kết quả tổng hợp không giới hạn theo 5 bản ghi hiển thị.
    public int? TotalCount { get; set; }

    public decimal? TotalAmount { get; set; }

    public DateTime? FromUtc { get; set; }

    public DateTime? ToUtc { get; set; }

    public string? AssistantRole { get; set; }

    public bool HasMore { get; set; }

    public string? ListWebPath { get; set; }

    // Thời điểm tra cứu; dữ liệu trong lịch sử là snapshot, không phải trạng thái trực tiếp.
    public DateTime? LookupAsOfUtc { get; set; }
}
