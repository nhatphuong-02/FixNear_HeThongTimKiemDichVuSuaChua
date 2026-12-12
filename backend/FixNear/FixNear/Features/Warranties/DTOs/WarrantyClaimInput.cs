using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public class WarrantyClaimInput
{
    [Required, StringLength(2000, MinimumLength = 10)]
    public string IssueDescription { get; set; } = null!;

    [Range(1, 2)]
    public int RepairMethod { get; set; } = 2;

    public int? AddressId { get; set; } = null;
}
