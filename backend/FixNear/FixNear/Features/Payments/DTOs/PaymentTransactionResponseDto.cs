namespace FixNear.Features.Payments.DTOs;

public class PaymentTransactionResponseDto
{
    public int PaymentTransactionId { get; set; }

    public string? TransactionCode { get; set; }

    public int Status { get; set; }

    public string? Message { get; set; }

    public DateTime CreatedAt { get; set; }
}
