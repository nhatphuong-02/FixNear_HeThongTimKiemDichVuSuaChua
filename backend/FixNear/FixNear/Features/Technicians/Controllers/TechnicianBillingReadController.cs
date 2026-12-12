using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Technicians.Controllers;

[ApiController]
[Authorize(Roles = "3")]
[Route("api/technician/repairs/{repairRequestId:int}/billing")]
public sealed class TechnicianBillingReadController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // KỸ THUẬT VIÊN XEM THÔNG TIN HÓA ĐƠN VÀ THANH TOÁN
    // =========================================================

    // Cho phép kỹ thuật viên xem thông tin hóa đơn,
    // chi tiết hóa đơn và lịch sử thanh toán của công việc được giao.
    // API chỉ hỗ trợ đọc dữ liệu, không chỉnh sửa hóa đơn.
    [HttpGet]
    public async Task<IActionResult> Get(int repairRequestId)
    {
        // Kiểm tra ID yêu cầu sửa chữa hợp lệ.
        if (repairRequestId <= 0)
        {
            return BadRequest(new
            {
                message = "Mã yêu cầu không hợp lệ."
            });
        }

        // Lấy ID kỹ thuật viên đang đăng nhập từ JWT.
        if (!int.TryParse(
                User.FindFirstValue(ClaimTypes.NameIdentifier),
                out var userId))
        {
            return Unauthorized();
        }

        // =====================================================
        // KIỂM TRA QUYỀN TRUY CẬP CÔNG VIỆC
        // =====================================================

        // Kỹ thuật viên chỉ được xem thông tin thanh toán nếu:
        // - Được phân công vào yêu cầu sửa chữa tương ứng.
        // - Tài khoản kỹ thuật viên khớp với người đang đăng nhập.
        // - Phân công có trạng thái 2 (đã chấp nhận công việc).
        var authorized = await db.RepairAssignment
            .AsNoTracking()
            .AnyAsync(a =>
                a.RepairRequestId == repairRequestId &&
                a.Technician.UserId == userId &&
                a.AssignmentStatus == 2);

        if (!authorized)
        {
            return NotFound(new
            {
                message = "Không tìm thấy công việc của bạn."
            });
        }

        // =====================================================
        // TRUY VẤN THÔNG TIN HÓA ĐƠN
        // =====================================================

        // Sử dụng AsNoTracking vì API chỉ đọc dữ liệu,
        // không thực hiện thay đổi thông tin hóa đơn.
        var invoice = await db.Invoice
            .AsNoTracking()
            .Where(i => i.RepairRequestId == repairRequestId)
            .Select(i => new
            {
                // Thông tin tổng quan của hóa đơn.
                i.InvoiceId,
                i.InvoiceNumber,
                i.RepairRequestId,
                i.IssuedAt,
                i.Status,
                i.TotalAmount,
                i.PaidAt,

                // =============================================
                // CHI TIẾT HÓA ĐƠN
                // =============================================

                // Lấy danh sách các dòng chi tiết hóa đơn,
                // sắp xếp theo ID tăng dần.
                Details = i.InvoiceDetail
                    .OrderBy(d => d.InvoiceDetailId)
                    .Select(d => new
                    {
                        d.Description,
                        d.Quantity,
                        d.UnitPrice,
                        d.Amount
                    })
                    .ToList(),

                // =============================================
                // LỊCH SỬ THANH TOÁN
                // =============================================

                // Lấy danh sách giao dịch thanh toán của hóa đơn.
                // Sắp xếp giao dịch mới nhất lên đầu danh sách.
                Payments = i.Payment
                    .OrderByDescending(p => p.CreatedAt)
                    .Select(p => new
                    {
                        p.PaymentId,
                        p.PaymentMethod,
                        p.Amount,
                        p.Status,
                        p.CreatedAt,
                        p.PaidAt
                    })
                    .ToList()
            })
            .FirstOrDefaultAsync();

        // =====================================================
        // TRẢ VỀ KẾT QUẢ
        // =====================================================

        // Lưu ý:
        // Nếu kỹ thuật viên có quyền xem công việc nhưng hóa đơn
        // chưa được phát hành, API vẫn trả về HTTP 200 OK
        // với data = null.
        //
        // Điều này giúp ứng dụng Mobile phân biệt giữa:
        // - HTTP 200, data = null: Chưa có hóa đơn.
        // - HTTP 404: Không tìm thấy công việc hoặc không có quyền.
        // - HTTP 401: Thông tin xác thực không hợp lệ.
        // - HTTP 403: Không có vai trò kỹ thuật viên phù hợp.
        return Ok(new
        {
            data = invoice
        });
    }
}