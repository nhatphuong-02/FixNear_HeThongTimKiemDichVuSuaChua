using FixNear.Features.Reviews.DTOs;
using Microsoft.AspNetCore.Http;

namespace FixNear.Features.Reviews.Interfaces;

public interface IReviewService
{
    // X16 - Tao danh gia
    Task<CreateReviewResult> CreateAsync(
        CreateReviewDto dto,
        int userId,
        IReadOnlyList<IFormFile>? images = null);

    // Đọc ảnh công khai của đánh giá đang được hiển thị.
    Task<ReviewImageContentDto?> GetImageAsync(Guid token);
    // X17 - Xem danh sach danh gia cua Shop
    Task<GetShopReviewsResult> GetByShopAsync(
        int shopId,
        int page,
        int pageSize);
    Task<GetTechnicianReviewsResult> GetByTechnicianAsync(int technicianId, int page, int pageSize);
    // X18 - Manager phan hoi danh gia
    Task<CreateReviewReplyResult> ReplyAsync(
        int reviewId,
        int managerUserId,
        CreateReviewReplyDto dto);
}
