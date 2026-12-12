using Microsoft.AspNetCore.Http;

namespace FixNear.Features.Reviews.DTOs;

// Form tải ảnh trực tiếp cùng nội dung đánh giá.
public class CreateReviewUploadDto : CreateReviewDto
{
    // Tối đa 10 ảnh, mỗi ảnh tối đa 3 MiB, tổng tối đa 25 MiB.
    public List<IFormFile> Images { get; set; } = new();
}
