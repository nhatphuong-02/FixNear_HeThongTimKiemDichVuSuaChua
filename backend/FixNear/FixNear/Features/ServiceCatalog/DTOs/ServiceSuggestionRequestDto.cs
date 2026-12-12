using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.ServiceCatalog.DTOs;

public sealed class ServiceSuggestionRequestDto
{
    [Required, StringLength(300, MinimumLength = 2)]
    public string Query { get; set; } = string.Empty;

    [Range(1, int.MaxValue)]
    public int? CategoryId { get; set; }

    // Chỉ gửi mô tả tới nhà cung cấp AI nếu người dùng chủ động đồng ý.
    public bool UseAi { get; set; }
}
