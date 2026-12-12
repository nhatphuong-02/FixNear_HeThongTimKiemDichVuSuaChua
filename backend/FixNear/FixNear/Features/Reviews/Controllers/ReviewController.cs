using FixNear.Domain.Enums;
using System.Security.Claims;
using FixNear.Features.Reviews.DTOs;
using FixNear.Features.Reviews.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Http;

namespace FixNear.Features.Reviews.Controllers
{
    [ApiController]
    [Authorize]
    [Route("api/reviews")]
    public class ReviewController : ControllerBase
    {
        private readonly IReviewService _reviewService;

        public ReviewController(IReviewService reviewService)
        {
            _reviewService = reviewService;
        }

        // ============================================
        // X16 - TAO DANH GIA
        // POST /api/reviews
        // ============================================
        [HttpPost]
        [Authorize(Roles = "1")]
        public async Task<IActionResult> CreateReview(
            [FromBody] CreateReviewDto dto)
        {
            return await CreateReviewInternal(dto);
        }

        // POST /api/reviews/upload: gửi thông tin và các tệp cùng một lần.
        [HttpPost("upload")]
        [Authorize(Roles = "1")]
        [Consumes("multipart/form-data")]
        [RequestSizeLimit(27 * 1024 * 1024)]
        [RequestFormLimits(MultipartBodyLengthLimit = 27 * 1024 * 1024)]
        public async Task<IActionResult> CreateReviewUpload(
            [FromForm] CreateReviewUploadDto dto)
        {
            return await CreateReviewInternal(dto, dto.Images);
        }

        // GET /api/reviews/images/{token}: ảnh thuộc đánh giá công khai.
        [HttpGet("images/{token:guid}")]
        [AllowAnonymous]
        public async Task<IActionResult> GetReviewImage(Guid token)
        {
            var image = await _reviewService.GetImageAsync(token);
            if (image == null)
            {
                return NotFound();
            }

            Response.Headers["X-Content-Type-Options"] = "nosniff";
            Response.Headers["Cache-Control"] = "no-store";
            return File(image.Content, image.ContentType);
        }

        // Dùng chung kiểm tra quyền và kết quả HTTP cho JSON và multipart.
        private async Task<IActionResult> CreateReviewInternal(
            CreateReviewDto dto,
            IReadOnlyList<IFormFile>? images = null)
        {
            // 1. Lay UserId tu JWT
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // 2. Goi ReviewService
            var result = await _reviewService.CreateAsync(
                dto,
                userId,
                images);

            // 3. Tra ket qua HTTP
            return result.Status switch
            {
                CreateReviewStatus.Success =>
                    StatusCode(201, new
                    {
                        message = "Tạo đánh giá thành công",
                        data = new
                        {
                            reviewId = result.ReviewId,
                            repairRequestId = result.RepairRequestId,
                            reviewType = dto.ReviewType,
                            rating = result.Rating,
                            imageCount = result.ImageCount
                        }
                    }),

                CreateReviewStatus.InvalidInput =>
                    BadRequest(new
                    {
                        message = "Thông tin đánh giá không hợp lệ"
                    }),

                CreateReviewStatus.RequestNotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy yêu cầu sửa chữa hoặc không có quyền đánh giá"
                    }),

                CreateReviewStatus.NotCompleted =>
                    Conflict(new
                    {
                        message = "Yêu cầu sửa chữa chưa hoàn tất"
                    }),

                CreateReviewStatus.NotPaid =>
                    Conflict(new
                    {
                        message = "Yêu cầu sửa chữa chưa được xác nhận thanh toán"
                    }),

                CreateReviewStatus.AlreadyReviewed =>
                    Conflict(new
                    {
                        message = "Đối tượng này đã được đánh giá cho yêu cầu sửa chữa"
                    }),

                CreateReviewStatus.TechnicianNotAssigned =>
                    Conflict(new
                    {
                        message = "Kỹ thuật viên không thuộc yêu cầu sửa chữa này"
                    }),

                CreateReviewStatus.InvalidImages =>
                    BadRequest(new
                    {
                        message = "Chỉ tải lên tối đa 10 ảnh JPEG, PNG hoặc WebP, mỗi ảnh tối đa 3 MiB, tổng tối đa 25 MiB; không nhập URL."
                    }),

                _ => StatusCode(500, new
                {
                    message = "Lỗi xử lý tạo đánh giá"
                })
            };
        }

        // ============================================
        // X17 - XEM DANH GIA CUA SHOP
        // GET /api/shops/{shopId}/reviews
        // ============================================

        [HttpGet("/api/shops/{shopId:int}/reviews")]
        [AllowAnonymous]
        public async Task<IActionResult> GetShopReviews(
            int shopId,
            [FromQuery] int page = 1,
            [FromQuery] int pageSize = 10)
        {
            // 1. Goi ReviewService
            var result = await _reviewService.GetByShopAsync(
                shopId,
                page,
                pageSize);

            // 2. Tra ket qua HTTP
            return result.Status switch
            {
                GetShopReviewsStatus.Success =>
                    Ok(new
                    {
                        message = "Lấy danh sách đánh giá thành công",
                        data = result.Data
                    }),

                GetShopReviewsStatus.InvalidInput =>
                    BadRequest(new
                    {
                        message = "Thông tin phân trang hoặc mã Shop không hợp lệ"
                    }),

                GetShopReviewsStatus.ShopNotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy cửa hàng"
                    }),

                _ => StatusCode(500, new
                {
                    message = "Lỗi xử lý danh sách đánh giá"
                })
            };
        }

        // ============================================

        // Xem danh gia rieng cua Technician (public, co phan trang).
        [HttpGet("/api/technicians/{technicianId:int}/reviews")]
        [AllowAnonymous]
        public async Task<IActionResult> GetTechnicianReviews(
            int technicianId, [FromQuery] int page = 1,
            [FromQuery] int pageSize = 10)
        {
            var result = await _reviewService.GetByTechnicianAsync(
                technicianId, page, pageSize);
            return result.Status switch
            {
                GetTechnicianReviewsStatus.Success => Ok(new
                {
                    message = "Lấy đánh giá kỹ thuật viên thành công",
                    data = result.Data
                }),
                GetTechnicianReviewsStatus.InvalidInput =>
                    BadRequest(new { message = "Tham số không hợp lệ" }),
                GetTechnicianReviewsStatus.TechnicianNotFound =>
                    NotFound(new { message = "Không tìm thấy kỹ thuật viên" }),
                _ => StatusCode(500)
            };
        }

        // X18 - PHAN HOI DANH GIA
        // POST /api/reviews/{id}/reply
        // ============================================

        [HttpPost("{id:int}/reply")]
        [Authorize(Roles = "2")]
        public async Task<IActionResult> ReplyToReview(
            int id,
            [FromBody] CreateReviewReplyDto dto)
        {
            // 1. Lay UserId cua Manager tu JWT
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // 2. Goi ReviewService
            var result = await _reviewService.ReplyAsync(
                id,
                userId,
                dto);

            // 3. Tra ket qua HTTP
            return result.Status switch
            {
                CreateReviewReplyStatus.Success =>
                    StatusCode(201, new
                    {
                        message = "Phản hồi đánh giá thành công",
                        data = new
                        {
                            replyId = result.ReplyId,
                            reviewId = result.ReviewId,
                            replyContent = result.ReplyContent
                        }
                    }),

                CreateReviewReplyStatus.InvalidInput =>
                    BadRequest(new
                    {
                        message = "Nội dung phản hồi không hợp lệ"
                    }),

                CreateReviewReplyStatus.ReviewNotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy đánh giá hoặc không có quyền phản hồi"
                    }),

                CreateReviewReplyStatus.AlreadyReplied =>
                    Conflict(new
                    {
                        message = "Đánh giá này đã được phản hồi"
                    }),

                _ => StatusCode(500, new
                {
                    message = "Lỗi xử lý phản hồi đánh giá"
                })
            };
        }
  
    }
}
