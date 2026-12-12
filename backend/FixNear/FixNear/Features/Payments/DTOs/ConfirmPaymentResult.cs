namespace FixNear.Features.Payments.DTOs;

public sealed class ConfirmPaymentResult
{
    public int StatusCode { get; set; }

    public string? Message { get; set; } = null;

    public int? PaymentId { get; set; } = null;

    public DateTime? PaidAt { get; set; } = null;

    public string? BankTransactionCode { get; set; } = null;

    public int? WarrantyCount { get; set; } = null;
}
