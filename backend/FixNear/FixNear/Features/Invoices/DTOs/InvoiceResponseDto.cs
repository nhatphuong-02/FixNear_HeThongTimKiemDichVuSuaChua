namespace FixNear.Features.Invoices.DTOs;

public class InvoiceResponseDto
{
    public int InvoiceId { get; set; }

    public int RepairRequestId { get; set; }

    public string InvoiceNumber { get; set; } = string.Empty;

    public int CustomerId { get; set; }

    public int ShopId { get; set; }

    public decimal TotalAmount { get; set; }

    public decimal TravelFee { get; set; }

    public decimal PlatformFee { get; set; }
    public decimal RepairSubtotal => TotalAmount - TravelFee - PlatformFee;

    public int Status { get; set; }

    public DateTime IssuedAt { get; set; }

    public DateTime? PaidAt { get; set; }

    public List<InvoiceDetailResponseDto> Details
    { get; set; } = new();
}
