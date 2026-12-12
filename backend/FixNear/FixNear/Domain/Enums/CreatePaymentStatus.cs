namespace FixNear.Domain.Enums;

public enum CreatePaymentStatus
{
    Success,
    InvalidInput,
    InvoiceNotFound,
    InvalidAmount,
    AlreadyPaid,
    PaymentAlreadyExists
}
