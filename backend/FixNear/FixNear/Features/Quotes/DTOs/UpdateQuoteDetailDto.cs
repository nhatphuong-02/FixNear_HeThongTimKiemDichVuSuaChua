using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Quotes.DTOs;

public sealed class UpdateQuoteDetailDto : CreateQuoteDetailDto
{
    // Null uses the current active shop price. Only a Manager/Owner can override.
    public decimal? UnitPrice { get; set; }
}
