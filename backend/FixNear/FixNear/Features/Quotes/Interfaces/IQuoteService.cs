using FixNear.Domain.Enums;
using FixNear.Features.Quotes.DTOs;

namespace FixNear.Features.Quotes.Interfaces;

public interface IQuoteService
{
    // X04 - Ky thuat vien tao bao gia
    Task<CreateQuoteResult> CreateAsync(
        int userId,
        CreateQuoteDto request);
    Task<CreateQuoteResult> UpdateDraftAsync(int quoteId, int userId, UpdateQuoteDto request);
    // X05 - Xem chi tiet bao gia
    Task<QuoteResponseDto?> GetByIdAsync(
        int quoteId,
        int userId,
        int roleType);
    // X06 - Manager gui bao gia cho khach hang
    Task<SendQuoteResult> SendAsync(
        int quoteId,
        int userId);
    // X07 - Customer chap nhan bao gia
    Task<AcceptQuoteResult> AcceptQuoteAsync(
        int quoteId,
        int userId);
    // X08 - Customer tu choi bao gia
    Task<RejectQuoteResult> RejectQuoteAsync(
        int quoteId,
        int userId);
    Task<QuoteVersionListResponseDto?> GetVersionsAsync(
        int quoteId,
        int userId,
        bool isCustomer,
        bool isManager,
        bool isTechnician,
        bool isAdmin,
        int page,
        int pageSize);
    Task<QuoteListResult<ManagerQuoteSummaryDto>> GetManagerQuotesAsync(int userId, int shopId, int repairRequestId, int page, int pageSize);
    Task<QuoteListResult<CustomerQuoteSummaryDto>> GetCustomerQuotesAsync(int userId, int repairRequestId, int page, int pageSize);
}
