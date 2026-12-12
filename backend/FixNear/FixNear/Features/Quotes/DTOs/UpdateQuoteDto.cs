using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Quotes.DTOs;

public sealed class UpdateQuoteDto
{
    public DateTime? ValidUntil { get; set; }

    public DateTime? ExpectedUpdatedAt { get; set; }
    [Required, MaxLength(350)]
    public string Reason { get; set; } = "";
    [Required, MinLength(1), MaxLength(100)]
    public List<UpdateQuoteDetailDto> Details { get; set; } = [];
}
