using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class ActivateManagerDto
{
    [Required, EmailAddress, MaxLength(200)]
    public string Email { get; set; } = "";

    [Required, RegularExpression("^[0-9]{6}$")]
    public string Code { get; set; } = "";

    [Required, MinLength(8), MaxLength(128)]
    [FixNear.Infrastructure.Validation.StrongPassword]
    public string Password { get; set; } = "";
}
