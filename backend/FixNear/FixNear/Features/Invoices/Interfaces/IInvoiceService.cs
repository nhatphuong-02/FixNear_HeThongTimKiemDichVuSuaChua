using FixNear.Features.Invoices.DTOs;

namespace FixNear.Features.Invoices.Interfaces;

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
}
