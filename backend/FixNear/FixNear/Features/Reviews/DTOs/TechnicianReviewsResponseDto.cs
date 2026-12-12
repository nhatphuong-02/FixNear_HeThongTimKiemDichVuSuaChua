namespace FixNear.Features.Reviews.DTOs;

public sealed class TechnicianReviewsResponseDto
{
    public int TechnicianId { get; set; }

    public int TotalCount { get; set; }

    public int Page { get; set; }

    public int PageSize { get; set; }

    public List<ReviewResponseDto> Reviews { get; set; } = new();
}
