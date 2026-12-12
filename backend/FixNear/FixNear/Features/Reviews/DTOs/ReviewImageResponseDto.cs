namespace FixNear.Features.Reviews.DTOs;

public class ReviewImageResponseDto
{
    public int ReviewImageId { get; set; }

    public string ImageUrl { get; set; } = string.Empty;

    public int DisplayOrder { get; set; }
}
