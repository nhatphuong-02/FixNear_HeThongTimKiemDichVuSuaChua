using FixNear.Domain.Enums;

namespace FixNear.Features.Invoices.DTOs;

public class GetInvoiceResult
{
    public GetInvoiceStatus Status { get; set; }

    public InvoiceResponseDto? Data { get; set; }
}
