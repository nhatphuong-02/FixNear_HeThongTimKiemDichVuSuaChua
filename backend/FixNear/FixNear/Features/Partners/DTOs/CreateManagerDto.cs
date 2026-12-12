using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class CreateManagerDto
{
    [Required, MaxLength(200)]
    public string FullName { get; set; } = "";

    [Required, EmailAddress, MaxLength(200)]
    public string Email { get; set; } = "";

    [MaxLength(20)]
    public string? Phone { get; set; }
}
