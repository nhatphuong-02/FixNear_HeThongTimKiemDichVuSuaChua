namespace FixNear.Features.Reviews.DTOs;

public class ReviewResponseDto
{
    public int ReviewId { get; set; }

    public int ShopId { get; set; }

    public int ReviewType { get; set; }

    public int? TechnicianId { get; set; }

    public int Rating { get; set; }

    public string? Comment { get; set; }

    public DateTime CreatedAt { get; set; }

    public List<ReviewImageResponseDto> Images { get; set; }
        = new();
}
