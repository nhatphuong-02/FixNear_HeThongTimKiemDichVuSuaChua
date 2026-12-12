using FixNear.Features.Payments.DTOs;

namespace FixNear.Features.Payments.Interfaces;

public interface IPaymentService
{
    // X14 - Tao yeu cau thanh toan
    Task<CreatePaymentResult> CreateAsync(
        CreatePaymentDto dto,
        int userId);
    // X15 - Xem thong tin thanh toan
    Task<GetPaymentResult> GetByIdAsync(
        int paymentId,
        int userId,
        int roleType);
    Task<ConfirmPaymentResult> ConfirmAsync(int paymentId, int userId, string code, int method);
}
