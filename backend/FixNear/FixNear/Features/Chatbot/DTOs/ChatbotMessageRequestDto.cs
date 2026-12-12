using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Chatbot.DTOs;

public class ChatbotMessageRequestDto
{
    [Required, StringLength(1000, MinimumLength = 2)]
    public string Message { get; set; } = string.Empty;

    // auto: nhận diện câu hỏi tiếng Việt; none: chỉ tư vấn thông thường.
    // Hoặc chọn rõ loại hồ sơ: repairs, schedules, quotes, invoices,
    // warranties, warrantyRequests, warrantySchedules.
    [StringLength(32)]
    public string? LookupType { get; set; }

    // ID của đúng loại hồ sơ; null để lấy tối đa 5 bản ghi gần nhất/phù hợp.
    [Range(1, int.MaxValue)]
    public int? LookupId { get; set; }

    // Phạm vi cửa hàng: BE luôn đối chiếu quyền hiện tại trước khi truy vấn.
    [Range(1, int.MaxValue)]
    public int? ShopId { get; set; }

    // Khoảng thời gian [From, To), dùng cho doanh thu và tìm KTV trống lịch.
    public DateTimeOffset? From { get; set; }

    public DateTimeOffset? To { get; set; }

    // Đồng ý gửi nội dung và ngữ cảnh tư vấn công khai đến Gemini.
    public bool UseAi { get; set; }

    // Chỉ tìm theo GPS khi khách chủ động cung cấp cả hai tọa độ.
    public bool FindNearby { get; set; }
    [Range(-90, 90)]
    public double? Latitude { get; set; }
    [Range(-180, 180)]
    public double? Longitude { get; set; }
    [Range(0.1, 100)]
    public double RadiusKm { get; set; } = 20;
    [Range(1, int.MaxValue)]
    public int? ServiceId { get; set; }
}
