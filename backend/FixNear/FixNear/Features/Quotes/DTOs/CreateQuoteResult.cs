using FixNear.Domain.Enums;

namespace FixNear.Features.Quotes.DTOs;

public class CreateQuoteResult
{
    public CreateQuoteStatus Status { get; set; }

    public int? QuoteId { get; set; }

    public decimal? TotalAmount { get; set; }
}
