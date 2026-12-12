using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public class WarrantyPolicyInput
{
    [Range(0, 3650)]
    public int Days { get; set; }

    [StringLength(2000)]
    public string? Terms { get; set; }
}
