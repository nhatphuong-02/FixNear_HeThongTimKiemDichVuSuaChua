namespace FixNear.Features.Quotes.DTOs;

public sealed class ManagerQuoteSummaryDto
{
    public int QuoteId { get; set; }

    public string QuoteNumber { get; set; } = "";

    public int Status { get; set; }

    public decimal TotalAmount { get; set; }

    public decimal TravelFee { get; set; }

    public decimal PlatformFee { get; set; }

    public bool IsSupplemental { get; set; }

    public DateTime? ValidUntil { get; set; }

    public DateTime CreatedAt { get; set; }
}
