using FixNear.Infrastructure.Security;
using FixNear.Infrastructure.Persistence;
using FixNear.Domain.Enums;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Reports.Controllers;

[ApiController]
[Authorize(Roles = "2,4")]
[Route("api/revenue")]
public sealed class RevenueController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // BÁO CÁO DOANH THU CỬA HÀNG
    // =========================================================

    // Thống kê số tiền thực tế đã nhận từ các giao dịch thành công.
    //
    // Lưu ý:
    // - Thời gian đầu vào được chuyển về UTC.
    // - Dữ liệu được thống kê theo ngày tại Việt Nam (UTC+7).
    // - Chỉ tính các khoản tiền đã nhận.
    // - Không phải lợi nhuận hoặc doanh thu dựa trên hóa đơn đã phát hành.
    [HttpGet]
    public async Task<IActionResult> Report(
        DateTimeOffset from,
        DateTimeOffset to,
        int? shopId = null)
    {
        // Chuyển thời gian truy vấn về UTC.
        var start = from.UtcDateTime;
        var end = to.UtcDateTime;

        // Kiểm tra khoảng thời gian báo cáo:
        // - Thời điểm bắt đầu phải hợp lệ.
        // - Thời điểm kết thúc phải sau thời điểm bắt đầu.
        // - Khoảng thời gian không được vượt quá 366 ngày.
        if (start == default ||
            end <= start ||
            end - start > TimeSpan.FromDays(366))
        {
            return BadRequest(new
            {
                message = "Khoảng báo cáo tối đa 366 ngày."
            });
        }

        // =====================================================
        // PHÂN QUYỀN XEM BÁO CÁO
        // =====================================================

        var admin = User.IsInRole("4");

        var memberships = Access.Shops(db, User.UserId());

        // Admin được phép xem báo cáo doanh thu toàn hệ thống.
        // Đối tác và quản lý chỉ được xem trong phạm vi quyền của mình.
        if (!admin)
        {
            if (shopId.HasValue)
            {
                // Kiểm tra quyền truy cập cửa hàng được chỉ định.
                if (!await memberships.AnyAsync(m =>
                        m.ShopId == shopId.Value))
                {
                    return NotFound();
                }
            }
            else
            {
                // Khi không chỉ định cửa hàng, chỉ lấy các cửa hàng
                // thuộc quyền sở hữu của tài khoản đối tác.
                memberships = memberships.Where(m =>
                    m.ShopRole == ShopRole.Owner &&
                    m.Manager.IsPartner);
            }
        }

        // =====================================================
        // TRUY VẤN GIAO DỊCH THANH TOÁN
        // =====================================================

        // Chỉ thống kê các giao dịch:
        // - Có trạng thái 2 (thanh toán thành công).
        // - Có thời điểm thanh toán.
        // - Nằm trong khoảng thời gian báo cáo [start, end).
        var payments = db.Payment
            .AsNoTracking()
            .Where(p =>
                p.Status == 2 &&
                p.PaidAt != null &&
                p.PaidAt >= start &&
                p.PaidAt < end);

        // Lọc theo cửa hàng nếu có shopId.
        if (shopId.HasValue)
        {
            payments = payments.Where(p =>
                p.Invoice.ShopId == shopId.Value);
        }

        // Giới hạn lịch sử doanh thu theo thời gian tham gia cửa hàng.
        // Áp dụng cho cả chủ sở hữu và quản lý.
        //
        // Chỉ lấy giao dịch có thời điểm thanh toán
        // và thời điểm phát hành hóa đơn từ ngày tham gia trở đi.
        if (!admin)
        {
            payments = payments.Where(p =>
                memberships.Any(m =>
                    m.ShopId == p.Invoice.ShopId &&
                    p.PaidAt >= m.JoinedAt &&
                    p.Invoice.IssuedAt >= m.JoinedAt));
        }

        // =====================================================
        // THỐNG KÊ DOANH THU THEO NGÀY
        // =====================================================

        // Nhóm giao dịch theo cửa hàng và ngày thanh toán.
        // Cộng thêm 7 giờ để thống kê theo ngày tại Việt Nam.
        var daily = await payments
            .GroupBy(p => new
            {
                p.Invoice.ShopId,
                Name = p.Invoice.Shop.ShopName,
                Day = p.PaidAt!.Value.AddHours(7).Date
            })
            .Select(g => new
            {
                shopId = g.Key.ShopId,
                shopName = g.Key.Name,
                date = g.Key.Day,

                // Tổng số tiền thực tế đã nhận.
                received = g.Sum(p => p.Amount),

                // Tổng phí di chuyển theo hóa đơn.
                travelFees = g.Sum(p => p.Invoice.TravelFee),

                // Tổng phí nền tảng theo hóa đơn.
                platformFees = g.Sum(p => p.Invoice.PlatformFee),

                // Số lượng giao dịch thanh toán thành công.
                payments = g.Count()
            })
            .OrderBy(x => x.date)
            .ToListAsync();

        // =====================================================
        // TỔNG HỢP VÀ TRẢ VỀ BÁO CÁO
        // =====================================================

        return Ok(new
        {
            // Thông tin khoảng thời gian báo cáo.
            from = start,
            to = end,

            currency = "VND",
            timeZone = "Asia/Ho_Chi_Minh",

            // Tổng số tiền đã nhận trong kỳ báo cáo.
            received = daily.Sum(x => x.received),

            // Tổng phí di chuyển.
            travelFees = daily.Sum(x => x.travelFees),

            // Tổng phí nền tảng.
            platformFees = daily.Sum(x => x.platformFees),

            // Số tiền còn lại của cửa hàng sau khi trừ phí nền tảng.
            // Lưu ý: Đây không phải lợi nhuận thực tế vì chưa trừ
            // chi phí linh kiện, nhân công và các chi phí vận hành khác.
            shopAmountAfterPlatformFee = daily.Sum(x =>
                x.received - x.platformFees),

            // Tổng số giao dịch thanh toán thành công.
            paymentCount = daily.Sum(x => x.payments),

            // =================================================
            // THỐNG KÊ DOANH THU THEO TỪNG CỬA HÀNG
            // =================================================

            shops = daily
                .GroupBy(x => new
                {
                    x.shopId,
                    x.shopName
                })
                .Select(g => new
                {
                    g.Key.shopId,
                    g.Key.shopName,

                    // Tổng số tiền cửa hàng đã nhận.
                    received = g.Sum(x => x.received),

                    // Tổng phí di chuyển của cửa hàng.
                    travelFees = g.Sum(x => x.travelFees),

                    // Tổng phí nền tảng của cửa hàng.
                    platformFees = g.Sum(x => x.platformFees),

                    // Số tiền còn lại sau khi trừ phí nền tảng.
                    shopAmountAfterPlatformFee = g.Sum(x =>
                        x.received - x.platformFees),

                    // Số lượng giao dịch thanh toán của cửa hàng.
                    paymentCount = g.Sum(x => x.payments)
                }),

            // Dữ liệu chi tiết theo ngày của từng cửa hàng,
            // phục vụ hiển thị biểu đồ và bảng thống kê doanh thu.
            daily
        });
    }
}