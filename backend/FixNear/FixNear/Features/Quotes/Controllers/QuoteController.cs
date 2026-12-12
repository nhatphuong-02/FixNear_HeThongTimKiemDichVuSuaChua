using FixNear.Domain.Enums;
using FixNear.Features.Quotes.DTOs;
using FixNear.Features.Quotes.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using System.Security.Claims;

namespace FixNear.Features.Quotes.Controllers
{
    [ApiController]
    [Authorize]
    [Route("api/quotes")]
    public class QuoteController : ControllerBase
    {
        private readonly IQuoteService _quoteService;

        public QuoteController(IQuoteService quoteService)
        {
            _quoteService = quoteService;
        }

        // =========================================================
        // X04 - KỸ THUẬT VIÊN TẠO BÁO GIÁ
        // POST /api/quotes
        // =========================================================

        [Authorize(Roles = "3")]
        [HttpPost]
        public async Task<IActionResult> CreateQuote(
            [FromBody] CreateQuoteDto request)
        {
            // Lấy ID của kỹ thuật viên đang đăng nhập từ JWT.
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // Gọi Service xử lý nghiệp vụ tạo báo giá.
            var result = await _quoteService.CreateAsync(
                userId,
                request);

            // Trả về kết quả HTTP tương ứng với trạng thái xử lý.
            return result.Status switch
            {
                CreateQuoteStatus.Success =>
                    Ok(new
                    {
                        message = "Tạo báo giá thành công",
                        quoteId = result.QuoteId,
                        totalAmount = result.TotalAmount
                    }),

                CreateQuoteStatus.NotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy công việc được giao"
                    }),

                CreateQuoteStatus.AssignmentNotAccepted =>
                    Conflict(new
                    {
                        message = "Kỹ thuật viên chưa nhận công việc"
                    }),

                CreateQuoteStatus.SurveyNotFound =>
                    Conflict(new
                    {
                        message = "Chưa có báo cáo khảo sát"
                    }),

                CreateQuoteStatus.InvalidData =>
                    BadRequest(new
                    {
                        message = "Dữ liệu báo giá không hợp lệ"
                    }),

                CreateQuoteStatus.InvalidItem =>
                    BadRequest(new
                    {
                        message = "Hạng mục báo giá không hợp lệ"
                    }),

                _ => StatusCode(500)
            };
        }

        // =========================================================
        // QUẢN LÝ CHỈNH SỬA BÁO GIÁ NHÁP
        // PUT /api/quotes/{id}
        // =========================================================

        // Cho phép đối tác hoặc quản lý chỉnh sửa báo giá nháp
        // trước khi gửi báo giá cho khách hàng.
        [Authorize(Roles = "2")]
        [HttpPut("{id:int}")]
        public async Task<IActionResult> UpdateDraft(
            int id,
            [FromBody] UpdateQuoteDto request)
        {
            // Xác thực ID người dùng từ JWT.
            if (!int.TryParse(
                    User.FindFirstValue(ClaimTypes.NameIdentifier),
                    out var userId))
            {
                return Unauthorized();
            }

            try
            {
                // Gọi Service cập nhật nội dung báo giá nháp.
                var result = await _quoteService.UpdateDraftAsync(
                    id,
                    userId,
                    request);

                return result.Status switch
                {
                    CreateQuoteStatus.Success =>
                        Ok(new
                        {
                            message = "Đã cập nhật báo giá nháp",
                            quoteId = result.QuoteId,
                            totalAmount = result.TotalAmount
                        }),

                    CreateQuoteStatus.NotFound =>
                        NotFound(new
                        {
                            message = "Không tìm thấy báo giá hoặc không có quyền"
                        }),

                    CreateQuoteStatus.InvalidStatus =>
                        Conflict(new
                        {
                            message = "Báo giá không còn chỉnh sửa được hoặc đã được cập nhật"
                        }),

                    CreateQuoteStatus.InvalidItem =>
                        BadRequest(new
                        {
                            message = "Hạng mục không có trong bảng giá đang hoạt động của Shop"
                        }),

                    _ => BadRequest(new
                    {
                        message = "Dữ liệu chỉnh sửa không hợp lệ"
                    })
                };
            }
            catch (Microsoft.EntityFrameworkCore.DbUpdateException)
            {
                // Xử lý trường hợp xảy ra xung đột dữ liệu
                // hoặc lỗi cập nhật dữ liệu trong database.
                return Conflict(new
                {
                    message = "Dữ liệu báo giá thay đổi, vui lòng tải lại"
                });
            }
        }

        // =========================================================
        // X05 - XEM CHI TIẾT BÁO GIÁ
        // GET /api/quotes/{id}
        // =========================================================

        // Lấy thông tin chi tiết báo giá theo phạm vi quyền người dùng.
        [HttpGet("{id:int}")]
        public async Task<IActionResult> GetQuote(int id)
        {
            // Lấy ID và vai trò của người dùng từ JWT.
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            var roleText = User.FindFirstValue(
                ClaimTypes.Role);

            // Kiểm tra thông tin xác thực hợp lệ.
            if (!int.TryParse(userIdText, out int userId) ||
                !int.TryParse(roleText, out int roleType))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // Gọi Service lấy báo giá và kiểm tra quyền truy cập.
            var quote = await _quoteService.GetByIdAsync(
                id,
                userId,
                roleType);

            if (quote == null)
            {
                return NotFound(new
                {
                    message = "Không tìm thấy báo giá hoặc không có quyền xem"
                });
            }

            return Ok(new
            {
                message = "Lấy thông tin báo giá thành công",
                data = quote
            });
        }

        // =========================================================
        // X06 - QUẢN LÝ GỬI BÁO GIÁ CHO KHÁCH HÀNG
        // PATCH /api/quotes/{id}/send
        // =========================================================

        [Authorize(Roles = "2")]
        [HttpPatch("{id:int}/send")]
        public async Task<IActionResult> SendQuote(int id)
        {
            // Lấy ID của người quản lý đang đăng nhập.
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // Gọi Service xử lý gửi báo giá cho khách hàng.
            // Chỉ báo giá ở trạng thái nháp mới được phép gửi.
            var result = await _quoteService.SendAsync(
                id,
                userId);

            return result switch
            {
                SendQuoteResult.Success =>
                    Ok(new
                    {
                        message = "Gửi báo giá thành công"
                    }),

                SendQuoteResult.NotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy báo giá hoặc không có quyền gửi"
                    }),

                SendQuoteResult.InvalidStatus =>
                    Conflict(new
                    {
                        message = "Báo giá không ở trạng thái nháp"
                    }),

                _ => StatusCode(500)
            };
        }

        // =========================================================
        // X07 - KHÁCH HÀNG CHẤP NHẬN BÁO GIÁ
        // PATCH /api/quotes/{id}/accept
        // =========================================================

        [Authorize(Roles = "1")]
        [HttpPatch("{id:int}/accept")]
        public async Task<IActionResult> AcceptQuote(int id)
        {
            // Lấy ID của khách hàng đang đăng nhập.
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // Gọi Service xử lý chấp nhận báo giá.
            // Service chịu trách nhiệm kiểm tra quyền sở hữu,
            // trạng thái báo giá và thời hạn hiệu lực.
            var result = await _quoteService.AcceptQuoteAsync(
                id,
                userId);

            return result switch
            {
                AcceptQuoteResult.Success =>
                    Ok(new
                    {
                        message = "Chấp nhận báo giá thành công"
                    }),

                AcceptQuoteResult.NotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy báo giá hoặc không có quyền chấp nhận"
                    }),

                AcceptQuoteResult.InvalidStatus =>
                    Conflict(new
                    {
                        message = "Báo giá chưa được gửi hoặc đã có phản hồi"
                    }),

                AcceptQuoteResult.Expired =>
                    Conflict(new
                    {
                        message = "Báo giá đã hết hạn"
                    }),

                _ => StatusCode(500)
            };
        }

        // =========================================================
        // X08 - KHÁCH HÀNG TỪ CHỐI BÁO GIÁ
        // PATCH /api/quotes/{id}/reject
        // =========================================================

        [Authorize(Roles = "1")]
        [HttpPatch("{id:int}/reject")]
        public async Task<IActionResult> RejectQuote(int id)
        {
            // Lấy ID của khách hàng đang đăng nhập.
            var userIdText = User.FindFirstValue(
                ClaimTypes.NameIdentifier);

            if (!int.TryParse(userIdText, out int userId))
            {
                return Unauthorized(new
                {
                    message = "Tài khoản không hợp lệ"
                });
            }

            // Gọi Service xử lý từ chối báo giá.
            var result = await _quoteService.RejectQuoteAsync(
                id,
                userId);

            return result switch
            {
                RejectQuoteResult.Success =>
                    Ok(new
                    {
                        message = "Từ chối báo giá thành công"
                    }),

                RejectQuoteResult.NotFound =>
                    NotFound(new
                    {
                        message = "Không tìm thấy báo giá hoặc không có quyền từ chối"
                    }),

                RejectQuoteResult.InvalidStatus =>
                    Conflict(new
                    {
                        message = "Báo giá chưa được gửi hoặc đã có phản hồi"
                    }),

                RejectQuoteResult.Expired =>
                    Conflict(new
                    {
                        message = "Báo giá đã hết hạn"
                    }),

                _ => StatusCode(500)
            };
        }

        // =========================================================
        // QUẢN LÝ LỊCH SỬ PHIÊN BẢN BÁO GIÁ
        // GET /api/quotes/{quoteId}/versions
        // =========================================================

        // Lấy lịch sử các phiên bản của báo giá.
        // Hỗ trợ phân trang và kiểm tra quyền theo vai trò người dùng.
        [HttpGet("{quoteId:int}/versions")]
        public async Task<IActionResult> GetVersions(
            int quoteId,
            int page = 1,
            int pageSize = 20)
        {
            // Xác thực ID người dùng từ JWT.
            if (!int.TryParse(
                    User.FindFirstValue(ClaimTypes.NameIdentifier),
                    out var userId))
            {
                return Unauthorized();
            }

            // Truyền thông tin vai trò vào Service:
            // Role 1: Khách hàng.
            // Role 2: Đối tác hoặc quản lý cửa hàng.
            // Role 3: Kỹ thuật viên.
            // Role 4: Admin.
            var result = await _quoteService.GetVersionsAsync(
                quoteId,
                userId,
                User.IsInRole("1"),
                User.IsInRole("2"),
                User.IsInRole("3"),
                User.IsInRole("4"),
                page,
                pageSize);

            return result == null
                ? NotFound()
                : Ok(result);
        }

        // =========================================================
        // QUẢN LÝ XEM DANH SÁCH BÁO GIÁ CỦA ĐƠN SỬA CHỮA
        // GET /api/shops/{shopId}/repairs/{repairRequestId}/quotes
        // =========================================================

        // Lấy danh sách báo giá thuộc một yêu cầu sửa chữa
        // tại cửa hàng mà người dùng có quyền quản lý.
        [HttpGet("~/api/shops/{shopId:int}/repairs/{repairRequestId:int}/quotes")]
        [Authorize(Roles = "2")]
        public async Task<IActionResult> GetManagerQuotes(
            int shopId,
            int repairRequestId,
            int page = 1,
            int pageSize = 10)
        {
            // Kiểm tra tính hợp lệ của các tham số:
            // - ID cửa hàng và yêu cầu sửa chữa phải lớn hơn 0.
            // - Số trang phải từ 1 trở lên.
            // - Mỗi trang chứa từ 1 đến 50 báo giá.
            if (shopId <= 0 ||
                repairRequestId <= 0 ||
                page < 1 ||
                pageSize is < 1 or > 50)
            {
                return BadRequest(new
                {
                    message = "Tham số không hợp lệ."
                });
            }

            // Lấy ID người dùng đang đăng nhập.
            if (!int.TryParse(
                    User.FindFirstValue(ClaimTypes.NameIdentifier),
                    out var userId))
            {
                return Unauthorized();
            }

            // Gọi Service lấy danh sách báo giá của đơn sửa chữa.
            var result = await _quoteService.GetManagerQuotesAsync(
                userId,
                shopId,
                repairRequestId,
                page,
                pageSize);

            // Người dùng không có quyền truy cập cửa hàng.
            if (result.StatusCode == 403)
                return Forbid();

            // Không tìm thấy tài nguyên tương ứng.
            if (result.StatusCode == 404)
                return NotFound();

            // Trả về danh sách báo giá và thông tin phân trang.
            return Ok(new
            {
                page,
                pageSize,
                total = result.Total,

                totalPages =
                    (result.Total + pageSize - 1) / pageSize,

                data = result.Data
            });
        }

        // =========================================================
        // KHÁCH HÀNG XEM DANH SÁCH BÁO GIÁ CỦA ĐƠN SỬA CHỮA
        // GET /api/customers/me/repair-requests/{repairRequestId}/quotes
        // =========================================================

        // Cho phép khách hàng xem danh sách báo giá
        // thuộc yêu cầu sửa chữa của mình.
        [HttpGet("~/api/customers/me/repair-requests/{repairRequestId:int}/quotes")]
        [Authorize(Roles = "1")]
        public async Task<IActionResult> GetCustomerQuotes(
            int repairRequestId,
            int page = 1,
            int pageSize = 10)
        {
            // Kiểm tra ID yêu cầu sửa chữa và tham số phân trang.
            // Sử dụng kiểu long khi tính vị trí bắt đầu phân trang
            // để tránh tràn số nguyên int.
            if (repairRequestId <= 0 ||
                page < 1 ||
                pageSize is < 1 or > 50 ||
                (long)(page - 1) * pageSize > int.MaxValue)
            {
                return BadRequest(new
                {
                    message = "Tham số không hợp lệ."
                });
            }

            // Lấy ID khách hàng từ JWT.
            if (!int.TryParse(
                    User.FindFirstValue(ClaimTypes.NameIdentifier),
                    out var userId))
            {
                return Unauthorized();
            }

            // Gọi Service lấy các báo giá thuộc yêu cầu sửa chữa
            // mà khách hàng có quyền truy cập.
            var result = await _quoteService.GetCustomerQuotesAsync(
                userId,
                repairRequestId,
                page,
                pageSize);

            if (result.StatusCode == 404)
            {
                return NotFound(new
                {
                    message = result.Message
                });
            }

            // Trả về danh sách báo giá và thông tin phân trang.
            return Ok(new
            {
                page,
                pageSize,
                total = result.Total,

                // Làm tròn lên để tính tổng số trang.
                totalPages = (int)Math.Ceiling(
                    result.Total / (double)pageSize),

                data = result.Data
            });
        }
    }
}