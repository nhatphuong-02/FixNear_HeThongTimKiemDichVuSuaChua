using FixNear.Domain.Enums;

namespace FixNear.Features.Reviews.DTOs;

public class CreateReviewReplyResult
{
    public CreateReviewReplyStatus Status { get; set; }

    public int? ReplyId { get; set; }

    public int? ReviewId { get; set; }

    public string? ReplyContent { get; set; }
}
