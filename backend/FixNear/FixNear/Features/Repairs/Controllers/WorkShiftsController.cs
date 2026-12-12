using FixNear.Infrastructure.Security;
using FixNear.Features.Repairs.DTOs;
using FixNear.Domain.Models.Repairs;
using System.Data;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Repairs.Controllers;

[ApiController]
[Authorize(Roles = "2,3")]
[Route("api/work-shifts")]
public sealed class WorkShiftsController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // LẤY DANH SÁCH CA LÀM VIỆC VÀ LỊCH HẸN
    // =========================================================

    // Đối tác, quản lý và kỹ thuật viên xem lịch làm việc
    // trong khoảng thời gian được chỉ định.
    // Hỗ trợ lọc theo cửa hàng và kỹ thuật viên.
    [HttpGet]
    public async Task<IActionResult> List(
        DateTimeOffset from,
        DateTimeOffset to,
        int? shopId = null,
        int? technicianId = null)
    {
        // Chuyển thời gian về UTC để thống nhất với database.
        var start = from.UtcDateTime;
        var end = to.UtcDateTime;

        // Khoảng thời gian truy vấn phải hợp lệ
        // và không được vượt quá 93 ngày.
        if (start == default ||
            end <= start ||
            end - start > TimeSpan.FromDays(93))
        {
            return BadRequest();
        }

        var uid = User.UserId();

        // Lấy các ca làm việc chưa bị hủy
        // và có thời gian giao với khoảng thời gian truy vấn.
        var q = db.WorkShifts
            .AsNoTracking()
            .Where(s =>
                !s.IsCancelled &&
                s.StartUtc < end &&
                s.EndUtc > start);

        // Lấy các lịch hẹn sửa chữa hiện hành, chưa bị hủy
        // và nằm trong khoảng thời gian cần truy vấn.
        var bookings = db.RepairSchedule
            .AsNoTracking()
            .Where(s =>
                s.IsCurrent &&
                s.CancelledAt == null &&
                s.StartTime < end &&
                s.EndTime > start);

        // =====================================================
        // PHÂN QUYỀN TRUY CẬP LỊCH LÀM VIỆC
        // =====================================================

        if (User.IsInRole("2"))
        {
            // Đối tác hoặc quản lý bắt buộc cung cấp shopId
            // và phải có quyền truy cập cửa hàng tương ứng.
            if (!shopId.HasValue ||
                !await Access.Shops(db, uid)
                    .AnyAsync(m => m.ShopId == shopId))
            {
                return NotFound();
            }

            // Chỉ lấy ca làm việc và lịch hẹn thuộc cửa hàng.
            q = q.Where(s => s.ShopId == shopId);

            bookings = bookings.Where(s =>
                s.RepairRequest.ShopId == shopId);
        }
        else
        {
            // Kỹ thuật viên chỉ được xem lịch làm việc của chính mình.
            var techs = db.TechnicianProfile
                .Where(t => t.UserId == uid)
                .Select(t => t.TechnicianId);

            q = q.Where(s =>
                techs.Contains(s.TechnicianId));

            bookings = bookings.Where(s =>
                techs.Contains(s.TechnicianId) && s.CustomerConfirmedAt != null);

            // Kỹ thuật viên có thể lọc thêm theo cửa hàng.
            if (shopId.HasValue)
            {
                q = q.Where(s => s.ShopId == shopId);

                bookings = bookings.Where(s =>
                    s.RepairRequest.ShopId == shopId);
            }
        }

        // Lọc lịch làm việc theo kỹ thuật viên cụ thể.
        if (technicianId.HasValue)
        {
            q = q.Where(s =>
                s.TechnicianId == technicianId);

            bookings = bookings.Where(s =>
                s.TechnicianId == technicianId);
        }

        // Trả về ca làm việc và lịch hẹn sửa chữa
        // để hiển thị trên giao diện lịch.
        return Ok(new
        {
            // Giới hạn tối đa 2000 ca làm việc mỗi lần truy vấn.
            shifts = await q
                .OrderBy(s => s.StartUtc)
                .Take(2000)
                .ToListAsync(),

            // Giới hạn tối đa 2000 lịch hẹn sửa chữa.
            appointments = await bookings
                .OrderBy(s => s.StartTime)
                .Take(2000)
                .Select(s => new
                {
                    s.RepairScheduleId,
                    s.RepairRequestId,
                    s.TechnicianId,
                    s.RepairRequest.ShopId,
                    s.StartTime,
                    s.EndTime,
                    s.Status,
                    s.CustomerConfirmedAt,
                    IsCustomerConfirmed = s.CustomerConfirmedAt.HasValue
                })
                .ToListAsync()
        });
    }

    // =========================================================
    // TẠO CA LÀM VIỆC CHO KỸ THUẬT VIÊN
    // =========================================================

    // Đối tác hoặc quản lý phân công ca làm việc
    // cho kỹ thuật viên thuộc cửa hàng.
    [HttpPost("shops/{shopId:int}")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Create(
        int shopId,
        ShiftInput dto)
    {
        var start = dto.Start.UtcDateTime;
        var end = dto.End.UtcDateTime;
        var uid = User.UserId();

        // Kiểm tra thời gian ca làm việc:
        // - Không được bắt đầu trong quá khứ.
        // - Thời gian kết thúc phải sau thời gian bắt đầu.
        // - Mỗi ca không được kéo dài quá 24 giờ.
        if (start < DateTime.UtcNow ||
            end <= start ||
            end - start > TimeSpan.FromHours(24))
        {
            return BadRequest();
        }

        // Sử dụng transaction Serializable để hạn chế
        // xung đột khi tạo nhiều ca làm việc đồng thời.
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra quyền thực hiện nghiệp vụ tại cửa hàng.
        if (!await Access.CanOperate(db, uid, shopId))
            return NotFound();

        // Kiểm tra kỹ thuật viên đủ điều kiện được phân ca:
        // - Đang thuộc cửa hàng.
        // - Quan hệ làm việc còn hiệu lực.
        // - Đã được xác minh.
        // - Tài khoản đang hoạt động.
        if (!await db.TechnicianShop.AnyAsync(t =>
                t.ShopId == shopId &&
                t.TechnicianId == dto.TechnicianId &&
                t.Status == TechnicianShopStatus.Active &&
                t.LeftAt == null &&
                t.Technician.IsVerified &&
                t.Technician.User.Status == 1))
        {
            return BadRequest(new
            {
                message = "Kỹ thuật viên không thuộc Shop."
            });
        }

        // =====================================================
        // KIỂM TRA TRÙNG CA VÀ XUNG ĐỘT LỊCH HẸN
        // =====================================================

        // Không cho phép tạo ca làm việc nếu:
        // - Trùng thời gian với ca làm việc hiện có.
        // - Trùng lịch hẹn tại cửa hàng khác.
        // - Lịch hẹn giao với ca mới nhưng không nằm hoàn toàn
        //   trong khoảng thời gian của ca mới.
        if (await db.WorkShifts.AnyAsync(s =>
                s.TechnicianId == dto.TechnicianId &&
                !s.IsCancelled &&
                s.StartUtc < end &&
                s.EndUtc > start) ||
            await db.RepairSchedule.AnyAsync(s =>
                s.TechnicianId == dto.TechnicianId &&
                s.IsCurrent &&
                s.CancelledAt == null &&
                s.StartTime < end &&
                s.EndTime > start &&
                (
                    s.RepairRequest.ShopId != shopId ||
                    s.StartTime < start ||
                    s.EndTime > end
                )))
        {
            return Conflict(new
            {
                message = "Trùng ca hoặc lịch hẹn."
            });
        }

        // =====================================================
        // KIỂM TRA LỊCH HẸN NẰM NGOÀI CA LÀM VIỆC
        // =====================================================

        // Xác định khoảng thời gian theo ngày tại Việt Nam (UTC+7),
        // sau đó chuyển mốc đầu ngày và cuối ngày về UTC.
        var dayStart = start
            .AddHours(7)
            .Date
            .AddHours(-7);

        // Trừ một Tick để không tính thêm ngày tiếp theo
        // nếu ca làm việc kết thúc đúng thời điểm 00:00.
        var dayEnd = end
            .AddTicks(-1)
            .AddHours(7)
            .Date
            .AddDays(1)
            .AddHours(-7);

        // Kiểm tra các lịch hẹn hiện hành có trạng thái 1 hoặc 2
        // trong những ngày chịu ảnh hưởng bởi ca làm việc mới.
        //
        // Không cho phép tạo ca nếu tồn tại lịch hẹn:
        // - Không được bao phủ hoàn toàn bởi ca mới tại cửa hàng.
        // - Không có ca làm việc hiện hữu phù hợp để bao phủ lịch hẹn.
        if (await db.RepairSchedule.AnyAsync(r =>
                r.TechnicianId == dto.TechnicianId &&
                r.IsCurrent &&
                r.CancelledAt == null &&
                (r.Status == 1 || r.Status == 2) &&
                r.StartTime < dayEnd &&
                r.EndTime > dayStart &&
                !(
                    r.RepairRequest.ShopId == shopId &&
                    r.StartTime >= start &&
                    r.EndTime <= end
                ) &&
                !db.WorkShifts.Any(s =>
                    s.TechnicianId == r.TechnicianId &&
                    s.ShopId == r.RepairRequest.ShopId &&
                    !s.IsCancelled &&
                    s.StartUtc <= r.StartTime &&
                    s.EndUtc >= r.EndTime)))
        {
            return Conflict(new
            {
                message = "Ca mới sẽ khiến lịch hẹn hiện có nằm ngoài ca làm việc."
            });
        }

        if (await db.WarrantySchedule.AnyAsync(r => r.TechnicianId == dto.TechnicianId && r.IsCurrent &&
            r.StartTime < dayEnd && r.EndTime > dayStart &&
            !(r.WarrantyRequest.Warranty.RepairRequest.ShopId == shopId && r.StartTime >= start && r.EndTime <= end) &&
            !db.WorkShifts.Any(w => w.TechnicianId == r.TechnicianId && w.ShopId == r.WarrantyRequest.Warranty.RepairRequest.ShopId &&
                !w.IsCancelled && w.StartUtc <= r.StartTime && w.EndUtc >= r.EndTime)))
            return Conflict(new { message = "Ca mới sẽ khiến lịch bảo hành hiện có nằm ngoài ca làm việc." });

        // =====================================================
        // KHỞI TẠO VÀ LƯU CA LÀM VIỆC
        // =====================================================

        var shift = new WorkShift
        {
            ShopId = shopId,
            TechnicianId = dto.TechnicianId,
            StartUtc = start,
            EndUtc = end,
            CreatedAt = DateTime.UtcNow,
            CreatedByUserId = uid
        };

        db.WorkShifts.Add(shift);

        // Gửi thông báo cho kỹ thuật viên được phân công ca mới.
        await Access.Notify(
            db,
            await db.TechnicianProfile
                .Where(t => t.TechnicianId == dto.TechnicianId)
                .Select(t => t.UserId)
                .ToListAsync(),
            "Lịch làm việc",
            "Bạn có ca làm việc mới.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(shift);
    }

    // =========================================================
    // HỦY CA LÀM VIỆC
    // =========================================================

    // Đối tác hoặc quản lý hủy ca làm việc đã phân công.
    // Không xóa bản ghi khỏi database để giữ lại lịch sử.
    [HttpDelete("shops/{shopId:int}/{id:int}")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Cancel(
        int shopId,
        int id)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra quyền thực hiện nghiệp vụ tại cửa hàng.
        if (!await Access.CanOperate(db, User.UserId(), shopId))
            return NotFound();

        // Tìm ca làm việc theo ID và cửa hàng tương ứng.
        var s = await db.WorkShifts
            .SingleOrDefaultAsync(s =>
                s.Id == id &&
                s.ShopId == shopId);

        if (s == null)
            return NotFound();

        // Nếu ca đã bị hủy thì trả về HTTP 204 No Content.
        // Không cần thực hiện lại thao tác hủy.
        if (s.IsCancelled)
            return NoContent();

        // Không cho phép hủy ca làm việc nếu:
        // - Ca đã đến thời điểm bắt đầu.
        // - Kỹ thuật viên có lịch hẹn hiện hành, chưa bị hủy
        //   và trùng với khoảng thời gian của ca.
        if (s.StartUtc <= DateTime.UtcNow ||
            await db.RepairSchedule.AnyAsync(r =>
                r.TechnicianId == s.TechnicianId &&
                r.IsCurrent &&
                r.CancelledAt == null &&
                r.StartTime < s.EndUtc &&
                r.EndTime > s.StartUtc))
        {
            return Conflict(new
            {
                message = "Ca đã bắt đầu hoặc có lịch hẹn."
            });
        }

        // Ca có lịch bảo hành đang giữ chỗ hoặc đã xác nhận không được hủy.
        if (await db.WarrantySchedule.AnyAsync(r => r.IsCurrent &&
            r.TechnicianId == s.TechnicianId && r.StartTime < s.EndUtc && r.EndTime > s.StartUtc))
            return Conflict(new { message = "Ca đang có lịch bảo hành." });

        // Đánh dấu ca làm việc đã bị hủy thay vì xóa dữ liệu.
        s.IsCancelled = true;

        // Thông báo cho kỹ thuật viên về việc hủy ca làm việc.
        await Access.Notify(
            db,
            await db.TechnicianProfile
                .Where(t => t.TechnicianId == s.TechnicianId)
                .Select(t => t.UserId)
                .ToListAsync(),
            "Lịch làm việc",
            "Một ca làm việc đã bị hủy.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return NoContent();
    }
}