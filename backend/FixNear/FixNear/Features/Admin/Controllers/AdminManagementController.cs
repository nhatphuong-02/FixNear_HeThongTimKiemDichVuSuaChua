using FixNear.Infrastructure.Security;
using FixNear.Features.Partners.Exceptions;
using System.Security.Claims;
using FixNear.Domain.Models.Partners;
using FixNear.Features.Partners.DTOs;
using FixNear.Features.Partners.Services;
using FixNear.Infrastructure.Persistence;
using FixNear.Domain.Enums;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Admin.Controllers;

[ApiController]
[Authorize(Roles = "4")]
[Route("api/admin")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class AdminManagementController(
    FixNearDbContext db,
    PartnerWorkflowService workflow,
    ILogger<AdminManagementController> logger) : ControllerBase
{
    // =========================================================
    // CÁC HÀM HỖ TRỢ
    // =========================================================

    // Lấy ID của Admin đang đăng nhập từ JWT.
    private int Uid => int.Parse(
        User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    // Kiểm tra tính hợp lệ của tham số phân trang.
    private static bool ValidPage(int page, int pageSize)
        => page is >= 1 and <= 100000 &&
           pageSize is >= 1 and <= 100;

    // Hàm phân trang dùng chung cho các API quản lý.
    private async Task<IActionResult> Page<T>(
        IQueryable<T> query,
        int page,
        int pageSize)
    {
        var total = await query.CountAsync();

        var items = await query
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .ToListAsync();

        return Ok(new
        {
            page,
            pageSize,
            total,
            totalPages = (total + pageSize - 1) / pageSize,
            items
        });
    }

    // Xử lý kết quả và ngoại lệ nghiệp vụ dùng chung.
    private async Task<IActionResult> Run<T>(Func<Task<T>> action)
    {
        try
        {
            return Ok(await action());
        }
        catch (WorkflowException ex)
        {
            return StatusCode(ex.Status, new
            {
                message = ex.Message
            });
        }
        catch (DbUpdateException ex)
        {
            logger.LogWarning(ex, "Admin workflow conflict");

            return Conflict(new
            {
                message = "Dữ liệu đã thay đổi; vui lòng tải lại."
            });
        }
    }

    // =========================================================
    // DASHBOARD - THỐNG KÊ TỔNG QUAN HỆ THỐNG
    // =========================================================

    // Lấy các số liệu tổng quan phục vụ trang quản trị Admin.
    [HttpGet("dashboard")]
    public async Task<IActionResult> Dashboard()
    {
        // Lấy các yêu cầu đang chờ Admin xét duyệt.
        var pending = db.PartnerRequests
            .AsNoTracking()
            .Where(r => r.State == RequestState.PendingAdmin);

        return Ok(new
        {
            // Thống kê người dùng.
            totalUsers = await db.User.CountAsync(),

            totalPartners = await db.ManagerProfile
                .CountAsync(p => p.IsPartner),

            totalManagers = await db.ManagerProfile
                .CountAsync(p => !p.IsPartner),

            // Thống kê cửa hàng.
            totalShops = await db.Shop.CountAsync(),

            activeShops = await db.Shop
                .CountAsync(s => s.IsVerified && s.Status == 1),

            // Thống kê kỹ thuật viên.
            totalTechnicians = await db.TechnicianProfile
                .CountAsync(),

            verifiedTechnicians = await db.TechnicianProfile
                .CountAsync(t => t.IsVerified),

            // Thống kê yêu cầu đang chờ xử lý.
            pendingRequests = await pending.CountAsync(),

            openComplaints = await db.Complaints
                .CountAsync(c => c.IsOpen),

            pendingCatalogProposals = await db.CatalogProposals
                .CountAsync(c => c.State == 1),

            // Thống kê số lượng yêu cầu chờ duyệt theo từng loại.
            pendingByKind = await pending
                .GroupBy(r => r.Kind)
                .Select(g => new
                {
                    kind = g.Key,
                    count = g.Count()
                })
                .ToListAsync()
        });
    }

    // =========================================================
    // QUẢN LÝ YÊU CẦU VÀ HỒ SƠ XÉT DUYỆT
    // =========================================================

    // Lấy danh sách yêu cầu nghiệp vụ trên toàn hệ thống.
    // Hỗ trợ phân trang, lọc theo loại, trạng thái và từ khóa.
    [HttpGet("requests")]
    public async Task<IActionResult> Requests(
        int page = 1,
        int pageSize = 20,
        int? kind = null,
        int? state = null,
        string? keyword = null)
    {
        // Kiểm tra tham số phân trang và giá trị Enum.
        if (!ValidPage(page, pageSize) ||
            (kind.HasValue &&
             !Enum.IsDefined(typeof(RequestKind), kind.Value)) ||
            (state.HasValue &&
             !Enum.IsDefined(typeof(RequestState), state.Value)))
        {
            return BadRequest(new
            {
                message = "Bộ lọc không hợp lệ."
            });
        }

        keyword = keyword?.Trim();

        var q = db.PartnerRequests.AsNoTracking();

        // Lọc theo loại yêu cầu.
        if (kind.HasValue)
            q = q.Where(r => (int)r.Kind == kind.Value);

        // Lọc theo trạng thái yêu cầu.
        if (state.HasValue)
            q = q.Where(r => (int)r.State == state.Value);

        // Kết hợp dữ liệu yêu cầu, người nộp và cửa hàng.
        // Sử dụng LEFT JOIN vì một số yêu cầu không liên quan đến cửa hàng.
        var rows =
            from r in q

            join u in db.User.AsNoTracking()
                on r.SubmittedByUserId equals u.UserId

            join s in db.Shop.AsNoTracking()
                on r.ShopId equals (int?)s.ShopId into shops

            from s in shops.DefaultIfEmpty()

            select new
            {
                r.PartnerRequestId,
                r.Kind,
                r.State,
                r.IsOpen,

                r.ShopId,
                shopName = s == null ? null : s.ShopName,

                r.TechnicianId,
                r.SubmittedByUserId,

                applicantName = u.FullName,
                applicantEmail = u.Email,

                r.RecipientUserId,
                r.RecipientEmail,

                r.CreatedAt,
                r.SubmittedAt,
                r.ReviewedAt,
                r.ReviewedByUserId,

                // Số lượng tài liệu minh chứng của yêu cầu.
                documentCount = db.PartnerDocuments.Count(d =>
                    d.PartnerRequestId == r.PartnerRequestId)
            };

        // Tìm kiếm theo tên, email người nộp,
        // tên cửa hàng hoặc email người nhận chuyển nhượng.
        if (!string.IsNullOrWhiteSpace(keyword))
        {
            rows = rows.Where(r =>
                r.applicantName.Contains(keyword) ||
                (r.applicantEmail != null &&
                 r.applicantEmail.Contains(keyword)) ||
                (r.shopName != null &&
                 r.shopName.Contains(keyword)) ||
                (r.RecipientEmail != null &&
                 r.RecipientEmail.Contains(keyword)));
        }

        // Ưu tiên sắp xếp theo thời điểm nộp hồ sơ.
        // Nếu chưa nộp thì sử dụng thời điểm tạo yêu cầu.
        return await Page(
            rows
                .OrderByDescending(r => r.SubmittedAt ?? r.CreatedAt)
                .ThenByDescending(r => r.PartnerRequestId),
            page,
            pageSize);
    }

    // Xem chi tiết yêu cầu nghiệp vụ với quyền Admin.
    [HttpGet("requests/{id:int}")]
    public Task<IActionResult> RequestDetail(int id)
        => Run(() => workflow.Detail(Uid, true, id));

    // Xét duyệt yêu cầu nghiệp vụ.
    // Logic phê duyệt, từ chối và yêu cầu bổ sung
    // được xử lý tại PartnerWorkflowService.
    [HttpPost("requests/{id:int}/review")]
    public Task<IActionResult> Review(int id, ReviewDto dto)
        => Run(() => workflow.Review(Uid, id, dto));

    // Tải xuống tài liệu minh chứng của yêu cầu.
    [HttpGet("documents/{id:int}")]
    public async Task<IActionResult> Document(int id)
    {
        try
        {
            var d = await workflow.Download(Uid, true, id);

            // Ngăn trình duyệt tự suy đoán kiểu nội dung của tệp.
            Response.Headers["X-Content-Type-Options"] = "nosniff";

            // Trả về tài liệu dưới dạng tệp tải xuống.
            return File(
                d.Content,
                "application/octet-stream",
                d.FileName);
        }
        catch (WorkflowException ex)
        {
            return StatusCode(ex.Status, new
            {
                message = ex.Message
            });
        }
    }

    // =========================================================
    // QUẢN LÝ CỬA HÀNG
    // =========================================================

    // Lấy danh sách cửa hàng trên toàn hệ thống.
    // Hỗ trợ lọc trạng thái, xác minh, chủ sở hữu và từ khóa.
    [HttpGet("shops")]
    public async Task<IActionResult> Shops(
        int page = 1,
        int pageSize = 20,
        int? status = null,
        bool? isVerified = null,
        int? ownerUserId = null,
        string? keyword = null)
    {
        // Kiểm tra phân trang và phạm vi trạng thái cửa hàng.
        if (!ValidPage(page, pageSize) || status is < 1 or > 6)
            return BadRequest();

        var q = db.Shop.AsNoTracking();

        keyword = keyword?.Trim();

        // Lọc theo trạng thái hoạt động.
        if (status.HasValue)
            q = q.Where(s => s.Status == status.Value);

        // Lọc theo trạng thái xác minh.
        if (isVerified.HasValue)
            q = q.Where(s => s.IsVerified == isVerified.Value);

        // Lọc theo tài khoản chủ sở hữu.
        if (ownerUserId.HasValue)
            q = q.Where(s => s.Manager.UserId == ownerUserId.Value);

        // Tìm kiếm theo tên cửa hàng hoặc mã số thuế.
        if (!string.IsNullOrWhiteSpace(keyword))
        {
            q = q.Where(s =>
                s.ShopName.Contains(keyword) ||
                (s.TaxCode != null &&
                 s.TaxCode.Contains(keyword)));
        }

        return await Page(
            q.OrderByDescending(s => s.ShopId)
                .Select(s => new
                {
                    s.ShopId,
                    s.ShopName,
                    s.Status,
                    s.IsVerified,
                    s.Phone,
                    s.Email,
                    s.LogoUrl,

                    // Thông tin chủ sở hữu cửa hàng.
                    ownerUserId = s.Manager.UserId,
                    ownerName = s.Manager.User.FullName,

                    s.Address.AddressLine,
                    s.CreatedAt,

                    // Đếm số lượng quản lý đang hoạt động tại cửa hàng.
                    managerCount = s.ShopMembers.Count(m =>
                        m.ShopRole == ShopRole.Manager &&
                        m.LeftAt == null &&
                        m.Status == ShopMemberStatus.Active)
                }),
            page,
            pageSize);
    }

    // Xem thông tin chi tiết cửa hàng.
    // Bao gồm chủ sở hữu, địa chỉ, quản lý và lịch sử yêu cầu.
    [HttpGet("shops/{id:int}")]
    public async Task<IActionResult> ShopDetail(int id)
    {
        var shop = await db.Shop
            .AsNoTracking()
            .Where(s => s.ShopId == id)
            .Select(s => new
            {
                s.ShopId,
                s.ShopName,
                s.Description,
                s.Phone,
                s.Email,
                s.LogoUrl,
                s.TaxCode,
                s.IsVerified,
                s.Status,
                s.CreatedAt,

                // Thông tin chủ sở hữu hiện tại.
                owner = new
                {
                    s.Manager.UserId,
                    s.Manager.User.FullName,
                    s.Manager.User.Email
                },

                // Thông tin địa chỉ cửa hàng.
                address = new
                {
                    s.Address.AddressLine,
                    s.Address.ProvinceId,
                    s.Address.WardId
                },

                // Danh sách quản lý chưa kết thúc phân công tại cửa hàng.
                managers = s.ShopMembers
                    .Where(m =>
                        m.ShopRole == ShopRole.Manager &&
                        m.LeftAt == null)
                    .Select(m => new
                    {
                        m.Manager.UserId,
                        m.Manager.User.FullName,
                        m.Manager.User.Email,
                        m.Status,

                        accountStatus = m.Manager.User.Status
                    })
                    .ToList()
            })
            .SingleOrDefaultAsync();

        if (shop == null)
            return NotFound();

        // Lấy tối đa 50 yêu cầu nghiệp vụ gần nhất của cửa hàng.
        var requests = await db.PartnerRequests
            .AsNoTracking()
            .Where(r => r.ShopId == id)
            .OrderByDescending(r => r.PartnerRequestId)
            .Take(50)
            .Select(r => new
            {
                r.PartnerRequestId,
                r.Kind,
                r.State,
                r.SubmittedAt,
                r.ReviewedAt
            })
            .ToListAsync();

        return Ok(new
        {
            shop,
            requests
        });
    }

    // =========================================================
    // QUẢN LÝ KỸ THUẬT VIÊN
    // =========================================================

    // Lấy danh sách kỹ thuật viên trên toàn hệ thống.
    // Hỗ trợ phân trang, lọc xác minh và tìm kiếm.
    [HttpGet("technicians")]
    public async Task<IActionResult> Technicians(
        int page = 1,
        int pageSize = 20,
        bool? isVerified = null,
        string? keyword = null)
    {
        if (!ValidPage(page, pageSize))
            return BadRequest();

        var q = db.TechnicianProfile.AsNoTracking();

        keyword = keyword?.Trim();

        // Lọc theo trạng thái xác minh kỹ thuật viên.
        if (isVerified.HasValue)
            q = q.Where(t => t.IsVerified == isVerified.Value);

        // Tìm kiếm theo họ tên hoặc email.
        if (!string.IsNullOrWhiteSpace(keyword))
        {
            q = q.Where(t =>
                t.User.FullName.Contains(keyword) ||
                (t.User.Email != null &&
                 t.User.Email.Contains(keyword)));
        }

        return await Page(
            q.OrderByDescending(t => t.TechnicianId)
                .Select(t => new
                {
                    t.TechnicianId,
                    t.UserId,
                    t.User.FullName,
                    t.User.Email,
                    t.User.Phone,
                    t.User.AvatarUrl,

                    // Phân biệt trạng thái tài khoản
                    // và trạng thái hoạt động của kỹ thuật viên.
                    accountStatus = t.User.Status,

                    t.TechnicianStatus,
                    t.IsVerified,
                    t.ExperienceYears,
                    t.CreatedAt
                }),
            page,
            pageSize);
    }

    // Xem thông tin chi tiết của một kỹ thuật viên.
    // Bao gồm hồ sơ cá nhân, chuyên môn và lịch sử yêu cầu.
    [HttpGet("technicians/{id:int}")]
    public async Task<IActionResult> TechnicianDetail(int id)
    {
        var technician = await db.TechnicianProfile
            .AsNoTracking()
            .Where(t => t.TechnicianId == id)
            .Select(t => new
            {
                t.TechnicianId,
                t.UserId,
                t.User.FullName,
                t.User.Email,
                t.User.Phone,
                t.User.AvatarUrl,

                t.IsVerified,
                t.Introduction,
                t.ExperienceYears,
                t.TechnicianStatus,

                accountStatus = t.User.Status,

                // Danh sách ID dịch vụ thuộc chuyên môn đã đăng ký.
                serviceIds = t.TechnicianSpecialization
                    .Select(s => s.ServiceId)
                    .ToList()
            })
            .SingleOrDefaultAsync();

        if (technician == null)
            return NotFound();

        // Lấy tối đa 50 yêu cầu nghiệp vụ gần nhất của kỹ thuật viên.
        var requests = await db.PartnerRequests
            .AsNoTracking()
            .Where(r => r.TechnicianId == id)
            .OrderByDescending(r => r.PartnerRequestId)
            .Take(50)
            .Select(r => new
            {
                r.PartnerRequestId,
                r.Kind,
                r.State,
                r.SubmittedAt,
                r.ReviewedAt
            })
            .ToListAsync();

        return Ok(new
        {
            technician,
            requests
        });
    }

    // =========================================================
    // QUẢN LÝ NGƯỜI DÙNG
    // =========================================================

    // Lấy danh sách tài khoản trên toàn hệ thống.
    // Hỗ trợ lọc theo vai trò, loại tài khoản, trạng thái và từ khóa.
    [HttpGet("users")]
    public async Task<IActionResult> Users(
        int page = 1,
        int pageSize = 20,
        int? roleType = null,
        bool? isPartner = null,
        int? status = null,
        string? keyword = null)
    {
        // Kiểm tra các tham số lọc.
        // isPartner chỉ áp dụng cho nhóm tài khoản RoleType = 2.
        if (!ValidPage(page, pageSize) ||
            roleType is < 1 or > 4 ||
            (isPartner.HasValue &&
             roleType.HasValue &&
             roleType != 2))
        {
            return BadRequest();
        }

        var q = db.User.AsNoTracking();

        keyword = keyword?.Trim();

        // Lọc theo vai trò tài khoản:
        // 1: Khách hàng.
        // 2: Đối tác hoặc quản lý cửa hàng.
        // 3: Kỹ thuật viên.
        // 4: Admin.
        if (roleType.HasValue)
            q = q.Where(u => u.RoleType == roleType.Value);

        // Phân biệt tài khoản đối tác và quản lý cửa hàng.
        if (isPartner.HasValue)
        {
            q = q.Where(u =>
                u.RoleType == 2 &&
                u.ManagerProfile != null &&
                u.ManagerProfile.IsPartner == isPartner.Value);
        }

        // Lọc theo trạng thái tài khoản.
        if (status.HasValue)
            q = q.Where(u => u.Status == status.Value);

        // Tìm kiếm theo họ tên, email hoặc số điện thoại.
        if (!string.IsNullOrWhiteSpace(keyword))
        {
            q = q.Where(u =>
                u.FullName.Contains(keyword) ||
                (u.Email != null &&
                 u.Email.Contains(keyword)) ||
                (u.Phone != null &&
                 u.Phone.Contains(keyword)));
        }

        return await Page(
            q.OrderByDescending(u => u.UserId)
                .Select(u => new
                {
                    u.UserId,
                    u.FullName,
                    u.Email,
                    u.Phone,
                    u.RoleType,
                    u.Status,
                    u.AvatarUrl,

                    // null: Không có hồ sơ đối tác/quản lý.
                    // true: Tài khoản đối tác.
                    // false: Tài khoản quản lý.
                    isPartner = u.ManagerProfile == null
                        ? (bool?)null
                        : u.ManagerProfile.IsPartner,

                    u.CreatedAt,
                    u.LastLoginAt
                }),
            page,
            pageSize);
    }

    // =========================================================
    // NHẬT KÝ HOẠT ĐỘNG HỆ THỐNG
    // =========================================================

    // Lấy danh sách nhật ký hoạt động trên toàn hệ thống.
    // Hỗ trợ lọc theo người thực hiện, mã HTTP,
    // tên thao tác và khoảng thời gian.
    [HttpGet("activity-logs")]
    public async Task<IActionResult> ListActivityLogs(
        int? actorUserId = null,
        int? statusCode = null,
        string? operation = null,
        DateTimeOffset? from = null,
        DateTimeOffset? to = null,
        int page = 1,
        int pageSize = 20)
    {
        // Chuẩn hóa tham số phân trang bằng hàm dùng chung.
        (page, pageSize) = Access.Page(page, pageSize);

        var q = db.ActivityLogs.AsNoTracking();

        // Lọc theo người dùng thực hiện thao tác.
        if (actorUserId.HasValue)
            q = q.Where(x => x.ActorUserId == actorUserId);

        // Lọc theo mã trạng thái HTTP.
        if (statusCode.HasValue)
            q = q.Where(x => x.StatusCode == statusCode);

        // Tìm kiếm theo tên thao tác.
        if (!string.IsNullOrWhiteSpace(operation))
            q = q.Where(x => x.Operation.Contains(operation));

        // Lọc từ thời điểm bắt đầu.
        // Chuyển thời gian về UTC để thống nhất với database.
        if (from.HasValue)
        {
            var start = from.Value.UtcDateTime;

            q = q.Where(x => x.CreatedAt >= start);
        }

        // Lọc đến trước thời điểm kết thúc.
        // Khoảng thời gian sử dụng điều kiện [from, to).
        if (to.HasValue)
        {
            var end = to.Value.UtcDateTime;

            q = q.Where(x => x.CreatedAt < end);
        }

        return Ok(new
        {
            page,
            pageSize,

            total = await q.CountAsync(),

            // Sắp xếp nhật ký theo ID giảm dần.
            items = await q
                .OrderByDescending(x => x.Id)
                .Skip((page - 1) * pageSize)
                .Take(pageSize)
                .ToListAsync()
        });
    }
}