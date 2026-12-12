using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class ReviewDto
{
    [Required, RegularExpression("^(approve|reject|revise)$")]
    public string Decision { get; set; } = "";

    [MaxLength(2000)]
    public string? Note { get; set; }

}
