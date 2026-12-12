using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public class WarrantyAction
{
    [Required, StringLength(500, MinimumLength = 3)]
    public string Note { get; set; } = null!;

    public int? TechnicianId { get; set; } = null;
}
