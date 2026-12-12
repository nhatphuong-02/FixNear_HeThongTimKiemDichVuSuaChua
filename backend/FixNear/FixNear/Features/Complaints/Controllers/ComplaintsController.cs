using FixNear.Infrastructure.Security;
using FixNear.Features.Complaints.DTOs;
using FixNear.Domain.Models.Complaints;
using System.ComponentModel.DataAnnotations;
using System.Data;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Complaints.Controllers;

[ApiController]
[Authorize(Roles = "1,2,4")]
[Route("api/complaints")]
public sealed class ComplaintsController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // PHÂN QUYỀN TRUY CẬP KHIẾU NẠI
    // =========================================================

    // Xác định phạm vi khiếu nại mà người dùng được phép truy cập.
    private IQueryable<Complaint> Scope()
    {
        var uid = User.UserId();

        // Admin được phép truy cập toàn bộ khiếu nại.
        if (User.IsInRole("4"))
            return db.Complaints;

        // Khách hàng chỉ được truy cập khiếu nại của chính mình.
        if (User.IsInRole("1"))
            return db.Complaints.Where(c => c.CustomerUserId == uid);

        // Đối tác hoặc quản lý chỉ được truy cập khiếu nại
        // thuộc cửa hàng mình có quyền quản lý và được tạo
        // kể từ thời điểm tham gia cửa hàng.
        var shops = Access.Shops(db, uid);

        return db.Complaints.Where(c =>
            shops.Any(m =>
                m.ShopId == c.ShopId &&
                c.CreatedAt >= m.JoinedAt));
    }

    // =========================================================
    // TẠO KHIẾU NẠI
    // =========================================================

    // Khách hàng tạo khiếu nại liên quan đến yêu cầu sửa chữa.
    [HttpPost]
    [Authorize(Roles = "1")]
    public async Task<IActionResult> Create(ComplaintInput dto)
    {
        var uid = User.UserId();

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra yêu cầu sửa chữa có thuộc về khách hàng hiện tại.
        var repair = await db.RepairRequest
            .Where(r =>
                r.RepairRequestId == dto.RepairRequestId &&
                r.Customer.UserId == uid)
            .Select(r => new
            {
                r.ShopId
            })
            .SingleOrDefaultAsync();

        if (repair == null)
            return NotFound();

        // Không cho phép một đơn sửa chữa có nhiều khiếu nại
        // đang được xử lý cùng lúc.
        if (await db.Complaints.AnyAsync(x =>
                x.RepairRequestId == dto.RepairRequestId &&
                x.IsOpen))
        {
            return Conflict(new
            {
                message = "Đơn đã có khiếu nại đang xử lý."
            });
        }

        // Kiểm tra tiêu đề và nội dung khiếu nại.
        if (string.IsNullOrWhiteSpace(dto.Subject) ||
            string.IsNullOrWhiteSpace(dto.Description))
        {
            return BadRequest();
        }

        // Khởi tạo khiếu nại mới ở trạng thái mở.
        var c = new Complaint
        {
            RepairRequestId = dto.RepairRequestId,
            ShopId = repair.ShopId,
            CustomerUserId = uid,
            Subject = dto.Subject.Trim(),
            Description = dto.Description.Trim(),
            State = 1,
            IsOpen = true,
            CreatedAt = DateTime.UtcNow
        };

        db.Complaints.Add(c);

        // Lưu khiếu nại trước để lấy ID phục vụ ghi lịch sử.
        await db.SaveChangesAsync();

        // Ghi nhận sự kiện khách hàng mở khiếu nại.
        db.ComplaintEvents.Add(new ComplaintEvent
        {
            ComplaintId = c.Id,
            ActorUserId = uid,
            State = 1,
            Note = "Khách hàng mở khiếu nại",
            CreatedAt = c.CreatedAt
        });

        // Lấy danh sách người dùng thuộc cửa hàng.
        var recipients = await Access.ShopUsers(db, c.ShopId);

        // Bổ sung toàn bộ Admin đang hoạt động vào danh sách nhận thông báo.
        recipients.AddRange(
            await db.User
                .Where(u =>
                    u.RoleType == 4 &&
                    u.Status == 1)
                .Select(u => u.UserId)
                .ToListAsync());

        // Gửi thông báo khi có khiếu nại mới.
        await Access.Notify(
            db,
            recipients,
            "Khiếu nại mới",
            "Có khiếu nại cần xử lý trong FixNear.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new
        {
            c.Id,
            c.State
        });
    }

    // =========================================================
    // TRA CỨU DANH SÁCH KHIẾU NẠI
    // =========================================================

    // Lấy danh sách khiếu nại theo phạm vi quyền truy cập.
    // Hỗ trợ phân trang và lọc theo cửa hàng, trạng thái.
    [HttpGet]
    public async Task<IActionResult> List(
        int? shopId = null,
        int? state = null,
        int page = 1,
        int pageSize = 20)
    {
        // Chuẩn hóa tham số phân trang.
        (page, pageSize) = Access.Page(page, pageSize);

        var q = Scope().AsNoTracking();

        // Lọc khiếu nại theo cửa hàng.
        if (shopId.HasValue)
            q = q.Where(c => c.ShopId == shopId);

        // Lọc khiếu nại theo trạng thái xử lý.
        if (state.HasValue)
            q = q.Where(c => c.State == state);

        return Ok(new
        {
            page,
            pageSize,

            total = await q.CountAsync(),

            // Sắp xếp theo ID giảm dần và thực hiện phân trang.
            items = await q
                .OrderByDescending(c => c.Id)
                .Skip((page - 1) * pageSize)
                .Take(pageSize)
                .ToListAsync()
        });
    }

    // =========================================================
    // CHI TIẾT KHIẾU NẠI
    // =========================================================

    // Lấy thông tin chi tiết và lịch sử xử lý của khiếu nại.
    [HttpGet("{id:int}")]
    public async Task<IActionResult> Detail(int id)
    {
        // Chỉ truy vấn khiếu nại thuộc phạm vi quyền của người dùng.
        var c = await Scope()
            .AsNoTracking()
            .SingleOrDefaultAsync(c => c.Id == id);

        if (c == null)
            return NotFound();

        return Ok(new
        {
            complaint = c,

            // Lấy toàn bộ lịch sử phản hồi và thay đổi trạng thái.
            events = await db.ComplaintEvents
                .AsNoTracking()
                .Where(e => e.ComplaintId == id)
                .OrderBy(e => e.Id)
                .ToListAsync()
        });
    }

    // =========================================================
    // PHẢN HỒI VÀ GIẢI QUYẾT KHIẾU NẠI
    // =========================================================

    // Các bên có quyền truy cập được phép gửi phản hồi khiếu nại.
    // Thao tác phản hồi không làm thay đổi trạng thái khiếu nại.
    [HttpPost("{id:int}/reply")]
    public Task<IActionResult> Reply(int id, ComplaintNote dto)
        => Change(id, dto, false);

    // Chỉ Admin được phép quyết định trạng thái xử lý khiếu nại.
    [HttpPost("{id:int}/resolve")]
    [Authorize(Roles = "4")]
    public Task<IActionResult> Resolve(int id, ComplaintNote dto)
        => Change(id, dto, true);

    // =========================================================
    // XỬ LÝ CHUNG NGHIỆP VỤ KHIẾU NẠI
    // =========================================================

    // Hàm dùng chung cho thao tác phản hồi và giải quyết khiếu nại.
    // review = false: Chỉ gửi phản hồi.
    // review = true: Cập nhật trạng thái xử lý và ghi nội dung phản hồi.
    private async Task<IActionResult> Change(
        int id,
        ComplaintNote dto,
        bool review)
    {
        // Nội dung phản hồi không được để trống.
        if (string.IsNullOrWhiteSpace(dto.Note))
            return BadRequest();

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra khiếu nại có tồn tại và thuộc quyền truy cập.
        var c = await Scope()
            .SingleOrDefaultAsync(c => c.Id == id);

        if (c == null)
            return NotFound();

        // Không cho phép tiếp tục xử lý khiếu nại đã đóng.
        if (!c.IsOpen)
            return Conflict();

        // Chỉ cập nhật trạng thái khi thực hiện thao tác xét duyệt.
        if (review)
        {
            // Các trạng thái được phép cập nhật: 2, 3 và 4.
            if (dto.State is not (2 or 3 or 4))
                return BadRequest();

            c.State = dto.State.Value;

            // Trạng thái 2: Khiếu nại vẫn đang được xử lý.
            // Trạng thái 3 hoặc 4: Khiếu nại được đóng.
            c.IsOpen = c.State == 2;

            // Ghi nhận thời điểm đóng nếu khiếu nại kết thúc.
            c.ClosedAt = c.IsOpen
                ? null
                : DateTime.UtcNow;
        }

        // Ghi lại nội dung phản hồi và trạng thái hiện tại
        // vào lịch sử xử lý khiếu nại.
        db.ComplaintEvents.Add(new ComplaintEvent
        {
            ComplaintId = id,
            ActorUserId = User.UserId(),
            State = c.State,
            Note = dto.Note.Trim(),
            CreatedAt = DateTime.UtcNow
        });

        // Lấy danh sách người dùng thuộc cửa hàng.
        var recipients = await Access.ShopUsers(db, c.ShopId);

        // Bổ sung khách hàng đã tạo khiếu nại.
        recipients.Add(c.CustomerUserId);

        // Bổ sung các Admin đang hoạt động.
        recipients.AddRange(
            await db.User
                .Where(u =>
                    u.RoleType == 4 &&
                    u.Status == 1)
                .Select(u => u.UserId)
                .ToListAsync());

        // Thông báo cập nhật cho các bên liên quan,
        // ngoại trừ người vừa thực hiện thao tác.
        await Access.Notify(
            db,
            recipients.Where(x => x != User.UserId()),
            "Cập nhật khiếu nại",
            "Có phản hồi mới trong FixNear.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new
        {
            c.Id,
            c.State
        });
    }
}