using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Repairs.DTOs;

public sealed class ScheduleResponseDto
{
    // Nullable để phát hiện request bỏ sót quyết định, thay vì mặc định từ chối.
    [Required]
    public bool? Accept { get; set; }

    [StringLength(500)]
    public string? Reason { get; set; }
}
