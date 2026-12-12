using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Fees.DTOs;

public class SettlementInput
{
    [Required,StringLength(100, MinimumLength=5)]
    public string Reference { get; set; } = null!;
}
