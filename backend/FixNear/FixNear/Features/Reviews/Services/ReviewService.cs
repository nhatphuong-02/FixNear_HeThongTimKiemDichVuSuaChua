
using System.Data;
using FixNear.Domain.Models.Reviews;
using FixNear.Domain.Enums;
using FixNear.Features.Reviews.DTOs;
using FixNear.Features.Reviews.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;
using Microsoft.AspNetCore.Http;

namespace FixNear.Features.Reviews.Services
{
    public class ReviewService : IReviewService
    {
        private readonly FixNearDbContext _context;

        // Trang thai KTV da chap nhan phan cong
        private const int AcceptedAssignment = 2;

        // Trang thai mac dinh cua danh gia
        private const int NewReviewStatus = 1;

        public ReviewService(FixNearDbContext context)
        {
            _context = context;
        }

        // ============================================
        // X16 - TAO DANH GIA
        // ============================================
        public async Task<CreateReviewResult> CreateAsync(
            CreateReviewDto dto,
            int userId,
            IReadOnlyList<IFormFile>? images = null)
        {
            // 1. Kiem tra du lieu dau vao
            if (userId <= 0 ||
                dto.RepairRequestId <= 0 ||
                dto.Rating < 1 ||
                dto.Rating > 5 ||
                (dto.ReviewType != 1 && dto.ReviewType != 2) ||
                (dto.ReviewType == 1 && dto.TechnicianId.HasValue) ||
                (dto.ReviewType == 2 && !dto.TechnicianId.HasValue) ||
                (dto.TechnicianId.HasValue &&
                 dto.TechnicianId.Value <= 0) ||
                (dto.Comment?.Length ?? 0) > 2000)
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.InvalidInput
                };
            }

            // 2. Chỉ chấp nhận ảnh tải lên trực tiếp.
            // Dữ liệu URL cũ vẫn được đọc, nhưng không được tạo mới từ URL tùy ý.
            if (dto.ImageUrls is { Count: > 0 } ||
                images is { Count: > 10 } ||
                (images?.Sum(file => file.Length) ?? 0) > 25L * 1024 * 1024 ||
                (images?.Any(file => file.Length <= 0 ||
                    file.Length > MaxImageBytes) ?? false))
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.InvalidImages
                };
            }

            // 3. Transaction tranh tao danh gia trung
            await using var transaction =
                await _context.Database.BeginTransactionAsync(
                    IsolationLevel.Serializable);

            // 4. Tim yeu cau sua chua cua Customer
            var request = await _context.RepairRequest
                .AsNoTracking()
                .Where(r =>
                    r.RepairRequestId == dto.RepairRequestId &&
                    r.Customer.UserId == userId)
                .Select(r => new
                {
                    r.RepairRequestId,
                    r.CustomerId,
                    r.ShopId,
                    r.CompletedAt
                })
                .FirstOrDefaultAsync();

            if (request == null)
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.RequestNotFound
                };
            }

            // 5. Yeu cau phai da hoan tat
            if (!request.CompletedAt.HasValue)
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.NotCompleted
                };
            }

            // 6. Hoa don phai da duoc xac nhan thanh toan
            bool isPaid = await _context.Invoice
                .AsNoTracking()
                .AnyAsync(i =>
                    i.RepairRequestId == request.RepairRequestId &&
                    i.PaidAt != null);

            if (!isPaid)
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.NotPaid
                };
            }

            // 7. Moi yeu cau chi duoc danh gia mot lan
            bool alreadyReviewed = await _context.Review
                .AnyAsync(r =>
                    r.RepairRequestId == request.RepairRequestId &&
                    r.ReviewType == dto.ReviewType);

            if (alreadyReviewed)
            {
                return new CreateReviewResult
                {
                    Status = CreateReviewStatus.AlreadyReviewed
                };
            }

            // 8. Kiem tra KTV neu Customer co chon
            if (dto.TechnicianId.HasValue)
            {
                bool technicianAssigned =
                    await _context.RepairAssignment
                        .AnyAsync(a =>
                            a.RepairRequestId ==
                                request.RepairRequestId &&
                            a.TechnicianId ==
                                dto.TechnicianId.Value &&
                            a.AssignmentStatus ==
                                AcceptedAssignment);

                if (!technicianAssigned)
                {
                    return new CreateReviewResult
                    {
                        Status =
                            CreateReviewStatus.TechnicianNotAssigned
                    };
                }
            }

            // Chỉ đọc nội dung ảnh sau khi xác minh quyền đánh giá.
            // Kiểm tra chữ ký tệp; không tin tên tệp và MIME do khách gửi.
            var uploadedImages = new List<ReviewImage>();
            if (images != null)
            {
                foreach (var file in images)
                {
                    await using var stream = new MemoryStream();
                    await file.CopyToAsync(stream);
                    var content = stream.ToArray();
                    var contentType = DetectImageType(content);

                    if (content.Length == 0 || content.Length > MaxImageBytes ||
                        contentType == null)
                    {
                        return new CreateReviewResult
                        {
                            Status = CreateReviewStatus.InvalidImages
                        };
                    }

                    uploadedImages.Add(new ReviewImage
                    {
                        ImageUrl = ImagePath(Guid.NewGuid()),
                        Content = content,
                        ContentType = contentType,
                        DisplayOrder = uploadedImages.Count + 1,
                        CreatedAt = DateTime.UtcNow
                    });
                }
            }

            // 9. Tao ban ghi Review
            var now = DateTime.UtcNow;

            var review = new Review
            {
                RepairRequestId = request.RepairRequestId,
                CustomerId = request.CustomerId,
                ShopId = request.ShopId,
                TechnicianId = dto.TechnicianId,
                ReviewType = dto.ReviewType,
                Rating = dto.Rating,
                Comment = string.IsNullOrWhiteSpace(dto.Comment)
                    ? null
                    : dto.Comment.Trim(),
                Status = NewReviewStatus,
                CreatedAt = now
            };

            // 10. Lưu ảnh và đánh giá trong cùng transaction.
            foreach (var image in uploadedImages)
            {
                review.ReviewImage.Add(image);
            }

            // 11. Luu Review va ReviewImage
            _context.Review.Add(review);

            await _context.SaveChangesAsync();

            // 12. Hoan tat transaction
            await transaction.CommitAsync();

            // 13. Tra ket qua
            return new CreateReviewResult
            {
                Status = CreateReviewStatus.Success,
                ReviewId = review.ReviewId,
                RepairRequestId = review.RepairRequestId,
                Rating = review.Rating,
                ImageCount = uploadedImages.Count
            };
        }

        // =========================================================
        // LƯU VÀ ĐỌC ẢNH ĐÁNH GIÁ
        // =========================================================
        private const int MaxImageBytes = 3 * 1024 * 1024;

        private static string ImagePath(Guid token)
        {
            return $"/api/reviews/images/{token:D}";
        }

        // Kiểm tra chữ ký định dạng phổ biến. Không hỗ trợ SVG, HTML hoặc tệp thực thi.
        // Đây là kiểm tra định dạng cơ bản, không phải giải mã hoặc quét mã độc toàn bộ ảnh.
        private static string? DetectImageType(byte[] content)
        {
            if (content.Length >= 4 && content[0] == 0xFF &&
                content[1] == 0xD8 && content[2] == 0xFF &&
                content[^2] == 0xFF && content[^1] == 0xD9)
            {
                return "image/jpeg";
            }

            if (content.Length >= 24 && content.AsSpan(0, 8).SequenceEqual(
                new byte[] { 137, 80, 78, 71, 13, 10, 26, 10 }) &&
                content.AsSpan(12, 4).SequenceEqual("IHDR"u8))
            {
                return "image/png";
            }

            if (content.Length >= 16 &&
                content.AsSpan(0, 4).SequenceEqual("RIFF"u8) &&
                content.AsSpan(8, 4).SequenceEqual("WEBP"u8))
            {
                return "image/webp";
            }

            return null;
        }

        // Chỉ phục vụ ảnh của đánh giá công khai (Status = 1).
        // Không trả dữ liệu ảnh vào API danh sách để tránh response quá lớn.
        public async Task<ReviewImageContentDto?> GetImageAsync(Guid token)
        {
            var path = ImagePath(token);

            return await _context.ReviewImage
                .AsNoTracking()
                .Where(image => image.ImageUrl == path &&
                    image.Content != null && image.ContentType != null &&
                    image.Review.Status == NewReviewStatus)
                .Select(image => new ReviewImageContentDto
                {
                    Content = image.Content!,
                    ContentType = image.ContentType!
                })
                .FirstOrDefaultAsync();
        }

        // ============================================
        // X17 - XEM DANH GIA CUA SHOP
        // ============================================
        public async Task<GetShopReviewsResult> GetByShopAsync(
            int shopId,
            int page,
            int pageSize)
        {
            // 1. Kiem tra du lieu dau vao
            if (shopId <= 0 ||
                page <= 0 ||
                pageSize <= 0 ||
                pageSize > 50 ||
                (long)(page - 1) * pageSize > int.MaxValue)
            {
                return new GetShopReviewsResult
                {
                    Status = GetShopReviewsStatus.InvalidInput
                };
            }

            // 2. Kiem tra Shop co ton tai khong
            bool shopExists = await _context.Shop
                .AsNoTracking()
                .AnyAsync(s => s.ShopId == shopId);

            if (!shopExists)
            {
                return new GetShopReviewsResult
                {
                    Status = GetShopReviewsStatus.ShopNotFound
                };
            }

            // 3. Lay danh sach danh gia cua Shop
            // Status = 1 hien la ma mac dinh.
            // Can xac nhan voi nhom day la trang thai
            // danh gia duoc phep hien thi cong khai.
            const int VisibleReviewStatus = 1;

            var query = _context.Review
                .AsNoTracking()
                .Where(r =>
                    r.ShopId == shopId &&
                    r.ReviewType == 1 &&
                    r.Status == VisibleReviewStatus);

            // 4. Dem tong so danh gia
            int totalCount = await query.CountAsync();

            // 5. Sap xep, phan trang va tra ve DTO
            var reviews = await query
                .OrderByDescending(r => r.CreatedAt)
                .ThenByDescending(r => r.ReviewId)
                .Skip((page - 1) * pageSize)
                .Take(pageSize)
                .Select(r => new ReviewResponseDto
                {
                    ReviewId = r.ReviewId,
                    ShopId = r.ShopId,
                    ReviewType = r.ReviewType,
                    TechnicianId = r.TechnicianId,
                    Rating = r.Rating,
                    Comment = r.Comment,
                    CreatedAt = r.CreatedAt,

                    Images = r.ReviewImage
                        .OrderBy(img => img.DisplayOrder)
                        .Select(img => new ReviewImageResponseDto
                        {
                            ReviewImageId = img.ReviewImageId,
                            ImageUrl = img.ImageUrl,
                            DisplayOrder = img.DisplayOrder
                        })
                        .ToList()
                })
                .ToListAsync();

            // 6. Dong goi ket qua
            var response = new ShopReviewsResponseDto
            {
                ShopId = shopId,
                TotalCount = totalCount,
                Page = page,
                PageSize = pageSize,
                Reviews = reviews
            };

            return new GetShopReviewsResult
            {
                Status = GetShopReviewsStatus.Success,
                Data = response
            };
        }

        // ============================================

        // Danh gia rieng cua Technician: chi nhung review loai 2.
        public async Task<GetTechnicianReviewsResult> GetByTechnicianAsync(
            int technicianId, int page, int pageSize)
        {
            if (technicianId <= 0 || page <= 0 || pageSize <= 0 ||
                pageSize > 50 || (long)(page - 1) * pageSize > int.MaxValue)
                return new() { Status = GetTechnicianReviewsStatus.InvalidInput };

            bool exists = await _context.TechnicianProfile.AsNoTracking()
                .AnyAsync(t => t.TechnicianId == technicianId);
            if (!exists)
                return new() { Status = GetTechnicianReviewsStatus.TechnicianNotFound };

            var query = _context.Review.AsNoTracking().Where(r =>
                r.TechnicianId == technicianId && r.ReviewType == 2 && r.Status == 1);
            int total = await query.CountAsync();
            var rows = await query
                .OrderByDescending(r => r.CreatedAt).ThenByDescending(r => r.ReviewId)
                .Skip((page - 1) * pageSize).Take(pageSize)
                .Select(r => new ReviewResponseDto
                {
                    ReviewId = r.ReviewId,
                    ShopId = r.ShopId,
                    ReviewType = r.ReviewType,
                    TechnicianId = r.TechnicianId,
                    Rating = r.Rating,
                    Comment = r.Comment,
                    CreatedAt = r.CreatedAt,
                    Images = r.ReviewImage.OrderBy(img => img.DisplayOrder)
                        .Select(img => new ReviewImageResponseDto
                        {
                            ReviewImageId = img.ReviewImageId,
                            ImageUrl = img.ImageUrl,
                            DisplayOrder = img.DisplayOrder
                        }).ToList()
                }).ToListAsync();
            return new()
            {
                Status = GetTechnicianReviewsStatus.Success,
                Data = new TechnicianReviewsResponseDto
                {
                    TechnicianId = technicianId,
                    Page = page,
                    PageSize = pageSize,
                    TotalCount = total,
                    Reviews = rows
                }
            };
        }

        // X18 - MANAGER PHAN HOI DANH GIA
        // ============================================
        public async Task<CreateReviewReplyResult> ReplyAsync(
            int reviewId,
            int managerUserId,
            CreateReviewReplyDto dto)
        {
            // 1. Kiem tra du lieu dau vao
            if (reviewId <= 0 ||
                managerUserId <= 0 ||
                dto == null ||
                string.IsNullOrWhiteSpace(dto.ReplyContent))
            {
                return new CreateReviewReplyResult
                {
                    Status = CreateReviewReplyStatus.InvalidInput
                };
            }

            string content = dto.ReplyContent.Trim();

            if (content.Length > 2000)
            {
                return new CreateReviewReplyResult
                {
                    Status = CreateReviewReplyStatus.InvalidInput
                };
            }

            // 2. Transaction han che phan hoi trung
            await using var transaction =
                await _context.Database.BeginTransactionAsync(
                    System.Data.IsolationLevel.Serializable);

            // 3. Tim danh gia cua Shop do Manager quan ly
            var review = await _context.Review
                .AsNoTracking()
                .Where(r =>
                    r.ReviewId == reviewId &&
                    r.ReviewType == 1 &&
                    _context.ShopMember.Any(sm =>
                        sm.ShopId == r.ShopId &&
                        sm.Manager.UserId == managerUserId &&
                        sm.LeftAt == null &&
                        sm.Status == ShopMemberStatus.Active &&
                        (sm.ShopRole == ShopRole.Owner ||
                         sm.ShopRole == ShopRole.Manager)))
                .Select(r => new
                {
                    r.ReviewId
                })
                .FirstOrDefaultAsync();

            if (review == null)
            {
                return new CreateReviewReplyResult
                {
                    Status = CreateReviewReplyStatus.ReviewNotFound
                };
            }

            // 4. Kiem tra danh gia da co phan hoi chua
            bool alreadyReplied = await _context.ReviewReply
                .AnyAsync(r => r.ReviewId == reviewId);

            if (alreadyReplied)
            {
                return new CreateReviewReplyResult
                {
                    Status = CreateReviewReplyStatus.AlreadyReplied
                };
            }

            // 5. Tao phan hoi moi
            var reply = new ReviewReply
            {
                ReviewId = reviewId,
                RepliedByUserId = managerUserId,
                ReplyContent = content,
                CreatedAt = DateTime.UtcNow
            };

            // 6. Luu vao database
            _context.ReviewReply.Add(reply);

            await _context.SaveChangesAsync();

            // 7. Hoan tat transaction
            await transaction.CommitAsync();

            // 8. Tra ket qua
            return new CreateReviewReplyResult
            {
                Status = CreateReviewReplyStatus.Success,
                ReplyId = reply.ReviewReplyId,
                ReviewId = reply.ReviewId,
                ReplyContent = reply.ReplyContent
            };
        }

    }
}
