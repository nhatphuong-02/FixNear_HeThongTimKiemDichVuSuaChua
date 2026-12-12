namespace FixNear.Domain.Enums;

public enum CreateInvoiceStatus
{
    Success,
    InvalidInput,
    NotFound,
    InvalidRequestStatus,
    QuoteNotAccepted,
    EmptyQuote,
    InvalidQuoteDetail,
    AlreadyExists
}
