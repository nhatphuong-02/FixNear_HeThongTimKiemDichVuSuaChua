using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Repairs.DTOs;

public sealed class ScheduleCancelDto
{
    [Required, StringLength(500)]
    public string Reason { get; set; } = string.Empty;
}
