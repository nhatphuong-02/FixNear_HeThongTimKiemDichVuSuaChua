using FixNear.Domain.Enums;

namespace FixNear.Features.Invoices.DTOs;

public class CreateInvoiceResult
{
    public CreateInvoiceStatus Status { get; set; }

    public int? InvoiceId { get; set; }

    public string? InvoiceNumber { get; set; }

    public decimal? TotalAmount { get; set; }
}
