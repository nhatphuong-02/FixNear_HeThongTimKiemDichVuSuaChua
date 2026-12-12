using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class TransferDto
{
    [Required, EmailAddress, MaxLength(200)]
    public string RecipientEmail { get; set; } = "";

    [Required, MaxLength(2000)]
    public string Reason { get; set; } = "";
}
