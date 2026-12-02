using FixNear.Features.Invoices.DTOs;

namespace FixNear.Features.Invoices.Interfaces
{
    public interface IInvoiceService
    {
        // X12 - Tao hoa don
        Task<CreateInvoiceResult> CreateAsync(
            CreateInvoiceDto dto,
            int userId);


        // X13 - Xem chi tiet hoa don
        Task<GetInvoiceResult> GetByIdAsync(
            int invoiceId,
            int userId,
            int roleType);
        // Technician - Xem hoa don theo yeu cau sua chua
        Task<GetInvoiceResult> GetByRepairRequestForTechnicianAsync(
            int repairRequestId,
            int userId);
    }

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

    public class CreateInvoiceResult
    {
        public CreateInvoiceStatus Status { get; set; }

        public int? InvoiceId { get; set; }

        public string? InvoiceNumber { get; set; }

        public decimal? TotalAmount { get; set; }
    }

    public enum GetInvoiceStatus
    {
        Success,
        NotFound
    }

    public class GetInvoiceResult
    {
        public GetInvoiceStatus Status { get; set; }

        public InvoiceResponseDto? Data { get; set; }
    }
}
