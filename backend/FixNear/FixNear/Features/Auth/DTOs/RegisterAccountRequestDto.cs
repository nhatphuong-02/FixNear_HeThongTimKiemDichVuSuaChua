using FixNear.Domain.Enums;
using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Auth.DTOs;

public class RegisterAccountRequestDto
{
    [Required]
    [MaxLength(200)]
    public string FullName { get; set; } = null!;

    [Required]
    [EmailAddress]
    [MaxLength(200)]
    public string Email { get; set; } = null!;

    [MaxLength(20)]
    public string? Phone { get; set; }

    public DateOnly? DateOfBirth { get; set; }

    public Gender? Gender { get; set; }

    [Required]
    [MinLength(8)]
    [MaxLength(128)]
    [FixNear.Infrastructure.Validation.StrongPassword]
    public string Password { get; set; } = null!;
}
