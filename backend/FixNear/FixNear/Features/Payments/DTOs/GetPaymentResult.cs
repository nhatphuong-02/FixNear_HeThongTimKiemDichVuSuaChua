using FixNear.Domain.Enums;

namespace FixNear.Features.Payments.DTOs;

public class GetPaymentResult
{
    public GetPaymentStatus Status { get; set; }

    public PaymentResponseDto? Data { get; set; }
}
