using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public sealed class WarrantyFeedbackInput
{
    [Required]
    public bool? Accepted { get; set; }

    [StringLength(500)]
    public string? Note { get; set; } = null;
}
