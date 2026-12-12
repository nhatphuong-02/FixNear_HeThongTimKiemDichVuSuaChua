using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class ReasonDto
{
    [Required, MaxLength(2000)]
    public string Reason { get; set; } = "";
}
