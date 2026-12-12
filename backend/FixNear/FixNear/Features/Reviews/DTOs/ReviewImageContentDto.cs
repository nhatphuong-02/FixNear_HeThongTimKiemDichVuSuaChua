namespace FixNear.Features.Reviews.DTOs;

// Dữ liệu nhị phân chỉ sử dụng khi phục vụ ảnh, không trả trong JSON đánh giá.
public class ReviewImageContentDto
{
    public byte[] Content { get; set; } = Array.Empty<byte>();

    public string ContentType { get; set; } = string.Empty;
}
