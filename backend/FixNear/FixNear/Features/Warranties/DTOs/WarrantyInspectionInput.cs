using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public sealed class WarrantyInspectionInput
{
    [Required]
    public bool? IsCovered { get; set; }

    [Required, StringLength(500, MinimumLength = 3)]
    public string Note { get; set; } = null!;
}
