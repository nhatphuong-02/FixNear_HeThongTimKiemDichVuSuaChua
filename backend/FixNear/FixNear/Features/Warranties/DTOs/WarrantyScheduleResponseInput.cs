using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public sealed class WarrantyScheduleResponseInput
{
    [Required]
    public bool? Accept { get; set; }

    [StringLength(500)]
    public string? Reason { get; set; } = null;
}
