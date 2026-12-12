using FixNear.Domain.Enums;

namespace FixNear.Features.Payments.DTOs;

public class CreatePaymentResult
{
    public CreatePaymentStatus Status { get; set; }

    public int? PaymentId { get; set; }

    public int? InvoiceId { get; set; }

    public decimal? Amount { get; set; }

    public int? PaymentMethod { get; set; }

    public int? PaymentStatus { get; set; }
}
