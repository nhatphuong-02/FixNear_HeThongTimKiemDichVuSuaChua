using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Auth.DTOs;

public class RefreshInput
{
    [Required,StringLength(96, MinimumLength=96)]
    public string RefreshToken { get; set; } = null!;
}
