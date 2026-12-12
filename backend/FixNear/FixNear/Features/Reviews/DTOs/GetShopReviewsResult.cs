using FixNear.Domain.Enums;

namespace FixNear.Features.Reviews.DTOs;

public class GetShopReviewsResult
{
    public GetShopReviewsStatus Status { get; set; }

    public ShopReviewsResponseDto? Data { get; set; }
}
