using FixNear.Domain.Enums;

namespace FixNear.Features.Reviews.DTOs;

public sealed class GetTechnicianReviewsResult
{
    public GetTechnicianReviewsStatus Status { get; set; }

    public FixNear.Features.Reviews.DTOs.TechnicianReviewsResponseDto? Data { get; set; }
}
