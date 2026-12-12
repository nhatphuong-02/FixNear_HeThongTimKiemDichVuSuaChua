namespace FixNear.Domain.Models.Reviews;

public partial class ReviewImage
{
    public int ReviewImageId { get; set; }

    public int ReviewId { get; set; }

    public string ImageUrl { get; set; } = null!;

    // Ảnh mới lưu nhị phân; ảnh URL cũ có hai trường này bằng NULL.
    public byte[]? Content { get; set; }

    public string? ContentType { get; set; }

    public int DisplayOrder { get; set; }

    public DateTime CreatedAt { get; set; }

    public virtual Review Review { get; set; } = null!;
}
