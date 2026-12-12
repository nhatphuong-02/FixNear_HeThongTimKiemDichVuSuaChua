using FixNear.Domain.Enums;

namespace FixNear.Features.Reviews.DTOs;

public class CreateReviewResult
{
    public CreateReviewStatus Status { get; set; }

    public int? ReviewId { get; set; }

    public int? RepairRequestId { get; set; }

    public int? Rating { get; set; }

    public int? ImageCount { get; set; }
}
