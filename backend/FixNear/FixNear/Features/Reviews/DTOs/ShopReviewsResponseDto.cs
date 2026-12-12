namespace FixNear.Features.Reviews.DTOs;

public class ShopReviewsResponseDto
{
    public int ShopId { get; set; }

    public int ReviewType { get; set; }

    public int TotalCount { get; set; }

    public int Page { get; set; }

    public int PageSize { get; set; }

    public List<ReviewResponseDto> Reviews { get; set; }
        = new();
}
