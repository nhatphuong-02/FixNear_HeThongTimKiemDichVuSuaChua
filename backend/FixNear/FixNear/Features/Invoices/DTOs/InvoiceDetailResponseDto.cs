namespace FixNear.Features.Invoices.DTOs;

public class InvoiceDetailResponseDto
{
    public int InvoiceDetailId { get; set; }

    public string Description { get; set; } = string.Empty;

    public decimal Quantity { get; set; }

    public decimal UnitPrice { get; set; }

    public decimal Amount { get; set; }
}
