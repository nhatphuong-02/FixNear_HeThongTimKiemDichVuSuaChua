namespace FixNear.Features.Quotes.DTOs;

public sealed class CustomerQuoteSummaryDto
{
    public int QuoteId { get; set; }

    public int RepairRequestId { get; set; }

    public string QuoteNumber { get; set; } = "";

    public decimal TotalAmount { get; set; }

    public decimal TravelFee { get; set; }

    public decimal PlatformFee { get; set; }

    public int Status { get; set; }

    public bool IsSupplemental { get; set; }

    public DateTime? ValidUntil { get; set; }

    public int? CustomerResponse { get; set; }

    public DateTime CreatedAt { get; set; }
}
