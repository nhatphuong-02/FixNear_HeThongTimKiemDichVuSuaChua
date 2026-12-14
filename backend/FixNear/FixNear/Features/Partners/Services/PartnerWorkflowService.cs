using FixNear.Features.Partners.Exceptions;
using System.Data;
using System.Text.Json;
using FixNear.Domain.Models.Technicians;
using System.Security.Cryptography;
using FixNear.Domain.Models.Identity;
using FixNear.Domain.Models.Locations;
using FixNear.Domain.Models.Managers;
using FixNear.Domain.Models.Partners;
using FixNear.Domain.Models.Shops;
using FixNear.Domain.Models.Messaging;
using FixNear.Domain.Models.Notifications;
using FixNear.Domain.Enums;
using FixNear.Features.Auth.Interfaces;
using FixNear.Features.Partners.DTOs;
using FixNear.Infrastructure.Geocoding;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Partners.Services;

public sealed class PartnerWorkflowService(
    FixNearDbContext db,
    IEmailService email,
    IAddressLocationService geocoding,
    ILogger<PartnerWorkflowService> logger)
{
    // =========================================================
    // CÁC HÀM HỖ TRỢ
    // =========================================================

    // Sử dụng thời gian UTC để thống nhất dữ liệu toàn hệ thống.
    private static DateTime Now => DateTime.UtcNow;

    // Chuẩn hóa địa chỉ email trước khi xử lý.
    private static string Normalize(string email)
        => email.Trim().ToLowerInvariant();

    // Kiểm tra điều kiện nghiệp vụ.
    // Nếu không thỏa mãn, trả về ngoại lệ kèm mã HTTP tương ứng.
    private static void Require(
        bool condition,
        string message,
        int status = 409)
    {
        if (!condition)
            throw new WorkflowException(message, status);
    }

    // Kiểm tra tài khoản đối tác đang hoạt động.
    private async Task<ManagerProfile> Partner(int uid)
        => await db.ManagerProfile.FirstOrDefaultAsync(m =>
            m.UserId == uid &&
            m.IsPartner &&
            m.User.Status == 1 &&
            m.User.RoleType == 2)
        ?? throw new WorkflowException(
            "Chỉ tài khoản đối tác được thực hiện thao tác này.",
            403);

    // Kiểm tra quyền sở hữu cửa hàng của đối tác.
    private async Task<Shop> Owner(int uid, int shopId)
    {
        var partner = await Partner(uid);

        return await db.Shop.FirstOrDefaultAsync(s =>
            s.ShopId == shopId &&
            s.ManagerId == partner.ManagerId &&
            s.ShopMembers.Any(m =>
                m.ManagerId == partner.ManagerId &&
                m.ShopRole == ShopRole.Owner &&
                m.Status == ShopMemberStatus.Active &&
                m.LeftAt == null))
            ?? throw new WorkflowException(
                "Không có quyền sở hữu cửa hàng.",
                403);
    }

    // Lấy thông tin yêu cầu nghiệp vụ theo ID.
    private async Task<PartnerRequest> Request(int id)
        => await db.PartnerRequests.SingleOrDefaultAsync(r =>
            r.PartnerRequestId == id)
        ?? throw new WorkflowException(
            "Không tìm thấy yêu cầu.",
            404);

    // Cập nhật trạng thái và ghi lại lịch sử xử lý yêu cầu.
    private void Record(
        PartnerRequest r,
        int uid,
        RequestState state,
        string? note = null)
    {
        r.State = state;

        // Xác định yêu cầu còn đang trong quá trình xử lý hay không.
        r.IsOpen = state is RequestState.Draft
            or RequestState.AwaitingRecipient
            or RequestState.PendingAdmin
            or RequestState.NeedsRevision;

        db.PartnerRequestEvents.Add(new PartnerRequestEvent
        {
            PartnerRequestId = r.PartnerRequestId,
            ActorUserId = uid,
            State = state,
            Note = note,
            CreatedAt = Now
        });
    }

    // Tạo thông báo cho danh sách người dùng.
    private void Notify(
        IEnumerable<int> userIds,
        string title,
        string body)
    {
        // Loại bỏ các ID trùng lặp để tránh gửi nhiều thông báo.
        var ids = userIds.Distinct().ToArray();

        if (ids.Length == 0)
            return;

        var n = new Notification
        {
            Title = title,
            Body = body,
            CreatedAt = Now
        };

        foreach (var uid in ids)
        {
            n.UserNotification.Add(new UserNotification
            {
                UserId = uid,
                CreatedAt = Now,
                IsRead = false
            });
        }

        db.Notification.Add(n);
    }

    // Gửi thông báo đến toàn bộ Admin đang hoạt động.
    private async Task NotifyAdmins(PartnerRequest r)
        => Notify(
            await db.User
                .Where(u => u.RoleType == 4 && u.Status == 1)
                .Select(u => u.UserId)
                .ToListAsync(),
            "Hồ sơ FixNear chờ xét duyệt",
            $"Yêu cầu #{r.PartnerRequestId}: {r.Kind}.");

    // Khởi tạo yêu cầu nghiệp vụ mới.
    private async Task<PartnerRequest> AddRequest(
        RequestKind kind,
        int uid,
        int? shopId,
        int? techId,
        RequestState state,
        string? reason = null,
        string? recipient = null)
    {
        // Không cho phép cửa hàng hoặc kỹ thuật viên
        // có nhiều yêu cầu đang xử lý cùng lúc.
        Require(
            !await db.PartnerRequests.AnyAsync(r =>
                r.IsOpen &&
                (
                    (shopId != null && r.ShopId == shopId) ||
                    (techId != null && r.TechnicianId == techId)
                )),
            "Đã có yêu cầu đang xử lý.");

        var r = new PartnerRequest
        {
            Kind = kind,
            State = state,
            IsOpen = true,
            SubmittedByUserId = uid,
            ShopId = shopId,
            TechnicianId = techId,
            Reason = reason,
            RecipientEmail = recipient,
            CreatedAt = Now
        };

        db.PartnerRequests.Add(r);

        // Lưu trước để lấy ID phục vụ việc ghi lịch sử.
        await db.SaveChangesAsync();

        Record(r, uid, state);

        return r;
    }

    // =========================================================
    // THÔNG TIN ĐỐI TÁC VÀ CỬA HÀNG
    // =========================================================

    // Lấy thông tin tài khoản và danh sách cửa hàng đang tham gia.
    public async Task<object> Me(int uid)
    {
        var profile = await db.ManagerProfile
            .AsNoTracking()
            .SingleOrDefaultAsync(m => m.UserId == uid);

        Require(
            profile != null,
            "Không có hồ sơ đối tác/quản lý.",
            403);

        var shops = await db.ShopMember
            .AsNoTracking()
            .Where(m =>
                m.ManagerId == profile!.ManagerId &&
                m.LeftAt == null &&
                m.Status == ShopMemberStatus.Active)
            .Select(m => new
            {
                m.ShopId,
                m.Shop.ShopName,
                m.Shop.Status,
                m.Shop.IsVerified,
                m.ShopRole
            })
            .ToListAsync();

        return new
        {
            accountType = profile!.IsPartner ? "Partner" : "Manager",
            profile.ManagerId,
            shops
        };
    }

    // Lấy danh sách cửa hàng thuộc quyền sở hữu của đối tác.
    // Hỗ trợ phân trang và lọc theo trạng thái.
    public async Task<object> OwnedShops(
        int uid,
        int page,
        int pageSize,
        int? status)
    {
        var p = await Partner(uid);

        // Kiểm tra tính hợp lệ của các tham số lọc và phân trang.
        Require(
            page is >= 1 and <= 100000 &&
            pageSize is >= 1 and <= 100 &&
            (status == null || status is >= 1 and <= 6),
            "Bộ lọc không hợp lệ.",
            400);

        var q = db.Shop
            .AsNoTracking()
            .Where(s =>
                s.ManagerId == p.ManagerId &&
                s.ShopMembers.Any(m =>
                    m.ManagerId == p.ManagerId &&
                    m.ShopRole == ShopRole.Owner &&
                    m.LeftAt == null &&
                    m.Status == ShopMemberStatus.Active));

        if (status.HasValue)
            q = q.Where(s => s.Status == status.Value);

        var total = await q.CountAsync();

        var items = await q
            .OrderByDescending(s => s.ShopId)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .Select(s => new
            {
                s.ShopId,
                s.ShopName,
                s.Status,
                s.IsVerified,
                s.LogoUrl,
                s.CreatedAt,
                s.Address.AddressLine,

                // ID của yêu cầu đang xử lý tại cửa hàng.
                openRequestId = db.PartnerRequests
                    .Where(r => r.ShopId == s.ShopId && r.IsOpen)
                    .Select(r => (int?)r.PartnerRequestId)
                    .FirstOrDefault(),

                // Số lượng quản lý đang hoạt động tại cửa hàng.
                managerCount = s.ShopMembers.Count(m =>
                    m.ShopRole == ShopRole.Manager &&
                    m.LeftAt == null &&
                    m.Status == ShopMemberStatus.Active)
            })
            .ToListAsync();

        return new
        {
            page,
            pageSize,
            total,
            totalPages = (total + pageSize - 1) / pageSize,
            items
        };
    }

    // =========================================================
    // ĐĂNG KÝ VÀ XÁC MINH CỬA HÀNG
    // =========================================================

    // Đối tác đăng ký tạo cửa hàng mới.
    public async Task<object> CreateShop(int uid, NewShopDto dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var p = await Partner(uid);

        // Kiểm tra phường/xã có thuộc tỉnh/thành phố đã chọn hay không.
        Require(
            await db.Ward.AnyAsync(w =>
                w.WardId == dto.WardId &&
                w.ProvinceId == dto.ProvinceId),
            "Địa chỉ không hợp lệ.",
            400);

        // Tạo địa chỉ mới cho cửa hàng.
        var address = new Address
        {
            OwnerType = 2,
            ProvinceId = dto.ProvinceId,
            WardId = dto.WardId,
            AddressLine = dto.AddressLine.Trim(),
            RecipientName = dto.RecipientName.Trim(),
            RecipientPhone = dto.RecipientPhone.Trim(),
            CreatedAt = Now
        };

        db.Address.Add(address);
        await db.SaveChangesAsync();

        // Cửa hàng mới được tạo ở trạng thái chờ xác minh.
        var shop = new Shop
        {
            ManagerId = p.ManagerId,
            AddressId = address.AddressId,
            ShopName = dto.ShopName.Trim(),
            Description = dto.Description?.Trim(),
            Phone = dto.Phone.Trim(),
            Email = dto.Email?.Trim(),
            TaxCode = dto.TaxCode?.Trim(),
            Status = (int)ShopStatus.Pending,
            IsVerified = false,
            CreatedAt = Now
        };

        db.Shop.Add(shop);
        await db.SaveChangesAsync();

        // Thiết lập quyền sở hữu cửa hàng cho đối tác.
        db.ShopMember.Add(new ShopMember
        {
            ManagerId = p.ManagerId,
            ShopId = shop.ShopId,
            ShopRole = ShopRole.Owner,
            Status = ShopMemberStatus.Active,
            JoinedAt = Now,
            CreatedAt = Now
        });

        // Tự động tạo hồ sơ xác minh ở trạng thái bản nháp.
        var r = await AddRequest(
            RequestKind.ShopVerification,
            uid,
            shop.ShopId,
            null,
            RequestState.Draft);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        // Xác định tọa độ địa lý sau khi đã commit transaction.
        // Lỗi geocoding không làm thất bại quá trình tạo cửa hàng.
        try
        {
            await geocoding.SaveLocationAsync(address.AddressId);
        }
        catch (Exception ex)
        {
            logger.LogWarning(
                ex,
                "Shop address geocoding failed for {ShopId}",
                shop.ShopId);
        }

        return new
        {
            shop.ShopId,
            requestId = r.PartnerRequestId,
            shop.Status
        };
    }

    // Chỉnh sửa hồ sơ đăng ký cửa hàng chưa được xác minh.
    // Chỉ chủ sở hữu hiện tại được tải bản nháp; không lấy ID người dùng từ body.
    public async Task<object> ReadShopApplication(int uid, int shopId)
    {
        var shop = await Owner(uid, shopId);
        return await db.Shop.AsNoTracking().Where(s => s.ShopId == shop.ShopId)
            .Select(s => new NewShopDto {
                ShopName = s.ShopName, Phone = s.Phone ?? "", Email = s.Email,
                TaxCode = s.TaxCode, Description = s.Description,
                ProvinceId = s.Address.ProvinceId, WardId = s.Address.WardId,
                AddressLine = s.Address.AddressLine, RecipientName = s.Address.RecipientName ?? "",
                RecipientPhone = s.Address.RecipientPhone ?? ""
            }).SingleAsync();
    }

    public async Task<object> EditShopApplication(
        int uid,
        int shopId,
        NewShopDto dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            !shop.IsVerified && shop.Status == 4,
            "Chỉ sửa hồ sơ cửa hàng chưa được duyệt.");

        // Không cho phép chỉnh sửa khi hồ sơ đang chờ Admin xét duyệt.
        Require(
            !await db.PartnerRequests.AnyAsync(r =>
                r.ShopId == shopId &&
                r.State == RequestState.PendingAdmin),
            "Hồ sơ đang chờ duyệt.");

        Require(
            await db.Ward.AnyAsync(w =>
                w.WardId == dto.WardId &&
                w.ProvinceId == dto.ProvinceId),
            "Địa chỉ không hợp lệ.",
            400);

        // Tạo địa chỉ thay thế, không chỉnh sửa hoặc xóa địa chỉ cũ.
        var address = new Address
        {
            OwnerType = 2,
            ProvinceId = dto.ProvinceId,
            WardId = dto.WardId,
            AddressLine = dto.AddressLine.Trim(),
            RecipientName = dto.RecipientName.Trim(),
            RecipientPhone = dto.RecipientPhone.Trim(),
            CreatedAt = Now
        };

        db.Address.Add(address);
        await db.SaveChangesAsync();

        // Cập nhật thông tin cửa hàng và liên kết đến địa chỉ mới.
        shop.AddressId = address.AddressId;
        shop.ShopName = dto.ShopName.Trim();
        shop.Description = dto.Description?.Trim();
        shop.Phone = dto.Phone.Trim();
        shop.Email = dto.Email?.Trim();
        shop.TaxCode = dto.TaxCode?.Trim();

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        try
        {
            await geocoding.SaveLocationAsync(address.AddressId);
        }
        catch (Exception ex)
        {
            logger.LogWarning(
                ex,
                "Geocoding failed for shop {ShopId}",
                shopId);
        }

        return new
        {
            shop.ShopId,
            shop.Status
        };
    }

    // Tạo hồ sơ xác minh mới cho cửa hàng chưa được duyệt.
    public async Task<PartnerRequest> NewShopVerification(
        int uid,
        int shopId)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            !shop.IsVerified &&
            shop.Status == (int)ShopStatus.Pending,
            "Cửa hàng không cần hồ sơ đăng ký mới.");

        var r = await AddRequest(
            RequestKind.ShopVerification,
            uid,
            shopId,
            null,
            RequestState.Draft);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // =========================================================
    // XÁC MINH KỸ THUẬT VIÊN
    // =========================================================

    // Tạo hồ sơ xác minh cho kỹ thuật viên.
    public async Task<PartnerRequest> NewTechnicianVerification(int uid)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var tech = await db.TechnicianProfile.SingleOrDefaultAsync(t =>
            t.UserId == uid &&
            t.User.Status == 1 &&
            t.User.RoleType == 3);

        Require(
            tech != null,
            "Không tìm thấy hồ sơ kỹ thuật viên.",
            403);

        Require(
            !tech!.IsVerified,
            "Kỹ thuật viên đã được xác minh.");

        var r = await AddRequest(
            RequestKind.TechnicianVerification,
            uid,
            null,
            tech.TechnicianId,
            RequestState.Draft);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // Tạo và nộp yêu cầu thay đổi chuyên môn trong một giao dịch.
    // Giữ chuyên môn hiện tại cho đến khi Admin phê duyệt.
    public async Task<PartnerRequest> RequestSpecializationChange(int uid, SpecializationChangeDto dto)
    {
        Require(dto.ExperienceYears is null or >= 0 and <= 60, "Số năm kinh nghiệm không hợp lệ.", 400);
        Require(dto.Introduction is null || dto.Introduction.Length <= 1000, "Giới thiệu tối đa 1000 ký tự.", 400);
        var ids = (dto.ServiceIds ?? new List<int>()).Distinct().ToList();
        Require(ids.Count is >= 1 and <= 100 && ids.All(i => i > 0), "Chọn ít nhất một chuyên môn hợp lệ (tối đa 100).", 400);
        Require(dto.Evidence is not null && dto.Evidence.Count is >= 1 and <= 5, "Cần từ 1 đến 5 ảnh minh chứng.", 400);
        Require(dto.Evidence.All(f => f.Length > 0 && f.Length <= 5 * 1024 * 1024), "Mỗi ảnh tối đa 5 MB.", 400);
        var documents = new List<PartnerDocument>();
        foreach (var file in dto.Evidence)
        {
            using var stream = new MemoryStream();
            await file.CopyToAsync(stream);
            var bytes = stream.ToArray();
            var type = bytes.AsSpan().StartsWith(new byte[] { 137,80,78,71,13,10,26,10 }) ? "image/png" :
                bytes.AsSpan().StartsWith(new byte[] { 255,216,255 }) ? "image/jpeg" : null;
            Require(type != null, "Chỉ chấp nhận ảnh PNG hoặc JPEG.", 400);
            var name = Path.GetFileName(file.FileName);
            documents.Add(new PartnerDocument
            {
                UploadedByUserId = uid, DocumentType = "qualification", FileName = name[..Math.Min(name.Length, 255)],
                ContentType = type!, Content = bytes, CreatedAt = Now
            });
        }

        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var tech = await db.TechnicianProfile.Include(t => t.TechnicianSpecialization)
            .SingleOrDefaultAsync(t => t.UserId == uid && t.User.Status == 1 && t.User.RoleType == 3);
        Require(tech != null, "Không tìm thấy hồ sơ kỹ thuật viên.", 403);
        var oldIds = tech!.TechnicianSpecialization.Select(s => s.ServiceId).ToList();
        Require(!oldIds.ToHashSet().SetEquals(ids), "Danh sách chuyên môn không thay đổi.", 400);
        var proposed = await db.Service.Where(s => ids.Contains(s.ServiceId) && s.IsActive)
            .OrderBy(s => s.ServiceName).Select(s => new SpecializationChoice(s.ServiceId, s.ServiceName)).ToListAsync();
        Require(proposed.Count == ids.Count, "Có chuyên môn không còn hoạt động.", 400);
        var previous = await db.Service.Where(s => oldIds.Contains(s.ServiceId))
            .OrderBy(s => s.ServiceName).Select(s => new SpecializationChoice(s.ServiceId, s.ServiceName)).ToListAsync();
        var r = await AddRequest(RequestKind.TechnicianSpecialization, uid, null, tech.TechnicianId, RequestState.Draft);
        r.SpecializationProposalJson = JsonSerializer.Serialize(new SpecializationProposal(previous, proposed,
            dto.ExperienceYears, dto.Introduction?.Trim()));
        foreach (var doc in documents)
        {
            doc.PartnerRequestId = r.PartnerRequestId;
            db.PartnerDocuments.Add(doc);
        }
        r.SubmittedAt = Now;
        Record(r, uid, RequestState.PendingAdmin, "Gửi đề nghị cập nhật chuyên môn kèm ảnh minh chứng.");
        await NotifyAdmins(r);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return r;
    }

    private static SpecializationProposal ReadSpecialization(PartnerRequest request)
        => JsonSerializer.Deserialize<SpecializationProposal>(request.SpecializationProposalJson ?? "null")
            ?? throw new WorkflowException("Không tìm thấy nội dung đề nghị chuyên môn.", 409);

    // =========================================================
    // CHUYỂN NHƯỢNG VÀ ĐÓNG CỬA HÀNG
    // =========================================================

    // Chủ cửa hàng tạo yêu cầu chuyển nhượng quyền sở hữu.
    public async Task<PartnerRequest> NewTransfer(
        int uid,
        int shopId,
        TransferDto dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            shop.IsVerified && shop.Status is 1 or 2,
            "Chỉ chuyển nhượng cửa hàng đã xác minh, không bị đình chỉ.");

        var recipient = Normalize(dto.RecipientEmail);

        // Không cho phép chủ cửa hàng tự chuyển nhượng cho chính mình.
        Require(
            !await db.User.AnyAsync(u =>
                u.UserId == uid &&
                u.Email == recipient),
            "Không thể chuyển nhượng cho chính mình.",
            400);

        // Người nhận có thể chưa có tài khoản trên hệ thống.
        // Nếu email đã tồn tại thì tài khoản phải là đối tác.
        // Không tự động chuyển đổi tài khoản khác thành tài khoản đối tác.
        Require(
            !await db.User.AnyAsync(u =>
                u.Email == recipient &&
                (
                    u.RoleType != 2 ||
                    u.ManagerProfile == null ||
                    !u.ManagerProfile.IsPartner
                )),
            "Email đã thuộc tài khoản không phải đối tác.",
            400);

        // Tạo yêu cầu ở trạng thái chờ người nhận phản hồi.
        var r = await AddRequest(
            RequestKind.Transfer,
            uid,
            shopId,
            null,
            RequestState.AwaitingRecipient,
            dto.Reason.Trim(),
            recipient);

        var recipients = await db.User
            .Where(u =>
                u.Email == recipient &&
                u.Status == 1)
            .Select(u => u.UserId)
            .ToListAsync();

        Notify(
            recipients,
            "Yêu cầu chuyển nhượng cửa hàng",
            $"Có yêu cầu #{r.PartnerRequestId} từ cửa hàng {shop.ShopName}. Đăng nhập để phản hồi.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        // Gửi email mời người nhận phản hồi yêu cầu chuyển nhượng.
        try
        {
            await email.SendPartnerTransferAsync(
                recipient,
                shop.ShopName);
        }
        catch (Exception ex)
        {
            logger.LogWarning(
                ex,
                "Transfer email delivery failed for {RequestId}",
                r.PartnerRequestId);
        }

        return r;
    }

    // Chủ cửa hàng gửi yêu cầu đóng cửa hàng vĩnh viễn.
    public async Task<PartnerRequest> NewClosure(
        int uid,
        int shopId,
        ReasonDto dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            shop.IsVerified && shop.Status is 1 or 2,
            "Cửa hàng không đủ điều kiện đóng.");

        var r = await AddRequest(
            RequestKind.Closure,
            uid,
            shopId,
            null,
            RequestState.PendingAdmin,
            dto.Reason.Trim());

        // Lưu trạng thái trước đó để có thể khôi phục
        // nếu yêu cầu đóng cửa hàng bị hủy hoặc từ chối.
        r.PreviousShopStatus = shop.Status;
        r.SubmittedAt = Now;

        shop.Status = (int)ShopStatus.Closing;

        await NotifyAdmins(r);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // =========================================================
    // TRA CỨU VÀ QUẢN LÝ YÊU CẦU
    // =========================================================

    // Lấy danh sách yêu cầu theo phạm vi quyền truy cập.
    public async Task<object> List(
        int uid,
        bool admin,
        int page,
        int? state,
        int? kind)
    {
        var accountEmail = await db.User
            .Where(u => u.UserId == uid)
            .Select(u => u.Email)
            .SingleAsync();

        var q = db.PartnerRequests
            .AsNoTracking()
            .AsQueryable();

        // Admin được xem toàn bộ yêu cầu.
        // Người dùng khác chỉ được xem yêu cầu liên quan đến mình.
        if (!admin)
        {
            var isPartner = await db.ManagerProfile.AnyAsync(p =>
                p.UserId == uid &&
                p.IsPartner);

            q = q.Where(r =>
                r.SubmittedByUserId == uid ||
                r.RecipientUserId == uid ||
                (
                    isPartner &&
                    r.RecipientUserId == null &&
                    r.RecipientEmail != null &&
                    r.RecipientEmail == accountEmail
                ));
        }

        if (state.HasValue)
            q = q.Where(r => (int)r.State == state);

        if (kind.HasValue)
            q = q.Where(r => (int)r.Kind == kind);

        // Giới hạn số trang hợp lệ, mỗi trang gồm 30 yêu cầu.
        page = Math.Clamp(page, 1, 100000);

        return new
        {
            total = await q.CountAsync(),
            page,

            items = await q
                .OrderByDescending(r => r.PartnerRequestId)
                .Skip((page - 1) * 30)
                .Take(30)
                .ToListAsync()
        };
    }

    // Kiểm tra quyền xem thông tin chi tiết yêu cầu.
    private async Task<bool> CanRead(
        PartnerRequest r,
        int uid,
        bool admin)
    {
        if (admin ||
            r.SubmittedByUserId == uid ||
            r.RecipientUserId == uid)
        {
            return true;
        }

        // Trường hợp người nhận chuyển nhượng chưa được liên kết ID.
        // Kiểm tra thông qua email của tài khoản đối tác.
        return r.RecipientUserId == null &&
               r.RecipientEmail != null &&
               await db.ManagerProfile.AnyAsync(p =>
                   p.UserId == uid &&
                   p.IsPartner &&
                   p.User.Email == r.RecipientEmail);
    }

    // Lấy chi tiết yêu cầu, tài liệu và lịch sử xử lý.
    public async Task<object> Detail(
        int uid,
        bool admin,
        int id)
    {
        var r = await Request(id);

        Require(
            await CanRead(r, uid, admin),
            "Không tìm thấy yêu cầu.",
            404);

        // Chỉ Admin được xem thông tin cá nhân của các bên liên quan.
        var applicant = admin
            ? await db.User
                .AsNoTracking()
                .Where(u => u.UserId == r.SubmittedByUserId)
                .Select(u => new
                {
                    u.UserId,
                    u.FullName,
                    u.Email,
                    u.Phone
                })
                .SingleOrDefaultAsync()
            : null;

        var recipient = admin
            ? await db.User
                .AsNoTracking()
                .Where(u => u.UserId == r.RecipientUserId)
                .Select(u => new
                {
                    u.UserId,
                    u.FullName,
                    u.Email,
                    u.Phone
                })
                .SingleOrDefaultAsync()
            : null;

        var reviewer = admin
            ? await db.User
                .AsNoTracking()
                .Where(u => u.UserId == r.ReviewedByUserId)
                .Select(u => new
                {
                    u.UserId,
                    u.FullName
                })
                .SingleOrDefaultAsync()
            : null;

        return new
        {
            request = r,
            applicant,
            recipient,
            reviewer,
            specialization = r.Kind == RequestKind.TechnicianSpecialization ? ReadSpecialization(r) : null,

            // Admin xem toàn bộ tài liệu.
            // Người dùng khác chỉ xem tài liệu do mình tải lên.
            documents = await db.PartnerDocuments
                .Where(d =>
                    d.PartnerRequestId == id &&
                    (admin || d.UploadedByUserId == uid))
                .Select(d => new
                {
                    d.PartnerDocumentId,
                    d.DocumentType,
                    d.FileName,
                    d.ContentType,
                    d.CreatedAt,
                    d.UploadedByUserId
                })
                .ToListAsync(),

            // Lịch sử thay đổi trạng thái của yêu cầu.
            history = await db.PartnerRequestEvents
                .Where(e => e.PartnerRequestId == id)
                .OrderBy(e => e.PartnerRequestEventId)
                .ToListAsync(),

            // Thông tin cửa hàng liên quan đến yêu cầu.
            shop = await db.Shop
                .Where(s => s.ShopId == r.ShopId)
                .Select(s => new
                {
                    s.ShopId,
                    s.ShopName,
                    s.TaxCode,
                    s.Status,
                    s.IsVerified,
                    s.Phone,
                    s.Email,
                    Address = s.Address.AddressLine
                })
                .SingleOrDefaultAsync(),

            // Thông tin kỹ thuật viên liên quan đến yêu cầu.
            technician = await db.TechnicianProfile
                .Where(t => t.TechnicianId == r.TechnicianId)
                .Select(t => new
                {
                    t.TechnicianId,
                    t.User.FullName,
                    t.ExperienceYears,
                    t.Introduction,
                    t.IsVerified
                })
                .SingleOrDefaultAsync()
        };
    }

    // Người nhận phản hồi đồng ý hoặc từ chối chuyển nhượng.
    public async Task<PartnerRequest> AcceptTransfer(
        int uid,
        int id,
        bool accept)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var p = await Partner(uid);
        var r = await Request(id);

        Require(
            r.Kind == RequestKind.Transfer &&
            r.State == RequestState.AwaitingRecipient,
            "Yêu cầu không chờ người nhận.");

        // Xác minh đúng tài khoản nhận chuyển nhượng.
        Require(
            r.SubmittedByUserId != uid &&
            await db.User.AnyAsync(u =>
                u.UserId == uid &&
                u.Email == r.RecipientEmail),
            "Không phải người nhận chuyển nhượng.",
            403);

        // Kiểm tra người gửi vẫn còn quyền sở hữu cửa hàng.
        await Owner(r.SubmittedByUserId, r.ShopId!.Value);

        r.RecipientUserId = p.UserId;

        if (accept)
        {
            // Người nhận đồng ý, chuyển hồ sơ về bản nháp
            // để hai bên tiếp tục bổ sung giấy tờ.
            r.AcceptedAt = Now;

            Record(
                r,
                uid,
                RequestState.Draft,
                "Người nhận đồng ý.");
        }
        else
        {
            Record(
                r,
                uid,
                RequestState.Rejected,
                "Người nhận từ chối.");
        }

        Notify(
            new[] { r.SubmittedByUserId },
            "Phản hồi chuyển nhượng",
            $"Yêu cầu #{id}: người nhận đã {(accept ? "đồng ý" : "từ chối")}.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // =========================================================
    // QUẢN LÝ TÀI LIỆU XÁC MINH
    // =========================================================

    // Tải lên tài liệu minh chứng cho yêu cầu nghiệp vụ.
    public async Task<object> Upload(
        int uid,
        int id,
        string type,
        IFormFile file)
    {
        type = type.Trim().ToLowerInvariant();

        // Danh sách các loại tài liệu được hệ thống hỗ trợ.
        Require(
            new[]
            {
                "identity",
                "business_license",
                "shop_photo",
                "qualification",
                "experience",
                "transfer_agreement",
                "authorization",
                "other"
            }.Contains(type),
            "Loại tài liệu không hợp lệ.",
            400);

        // Giới hạn kích thước mỗi tệp tối đa 5 MB.
        Require(
            file != null &&
            file.Length > 0 &&
            file.Length <= 5 * 1024 * 1024,
            "Tệp phải từ 1 byte đến 5 MB.",
            400);

        using var ms = new MemoryStream();

        await file!.CopyToAsync(ms);

        var bytes = ms.ToArray();

        // Kiểm tra định dạng tệp thông qua chữ ký đầu tệp,
        // không chỉ dựa vào phần mở rộng hoặc Content-Type từ client.
        string? contentType = bytes.AsSpan().StartsWith("%PDF-"u8)
            ? "application/pdf"
            : bytes.AsSpan().StartsWith(
                new byte[] { 137, 80, 78, 71, 13, 10, 26, 10 })
                ? "image/png"
                : bytes.AsSpan().StartsWith(
                    new byte[] { 255, 216, 255 })
                    ? "image/jpeg"
                    : null;

        Require(
            contentType != null,
            "Chỉ chấp nhận PDF, PNG, JPEG.",
            400);

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var r = await Request(id);
        Require(PartnerDocumentPolicy.Allows(r.Kind, type), "Loại tài liệu không phù hợp với hồ sơ này.", 400);

        // Chỉ người tạo yêu cầu hoặc người nhận chuyển nhượng
        // được phép tải tài liệu lên.
        Require(
            r.SubmittedByUserId == uid ||
            r.RecipientUserId == uid,
            "Không có quyền tải hồ sơ.",
            403);

        // Chỉ cho phép bổ sung tài liệu ở các trạng thái phù hợp.
        Require(
            r.State is RequestState.Draft
                or RequestState.NeedsRevision
                or RequestState.AwaitingRecipient,
            "Hồ sơ đã khóa.");

        // Mỗi yêu cầu được phép chứa tối đa 20 tài liệu.
        Require(
            await db.PartnerDocuments.CountAsync(d =>
                d.PartnerRequestId == id) < 20,
            "Tối đa 20 tệp mỗi yêu cầu.");

        var doc = new PartnerDocument
        {
            PartnerRequestId = id,
            UploadedByUserId = uid,
            DocumentType = type,

            // Loại bỏ phần đường dẫn và giới hạn tên tệp 255 ký tự.
            FileName = Path.GetFileName(file.FileName)[
                ..Math.Min(
                    Path.GetFileName(file.FileName).Length,
                    255)],

            ContentType = contentType!,
            Content = bytes,
            CreatedAt = Now
        };

        db.PartnerDocuments.Add(doc);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return new
        {
            doc.PartnerDocumentId,
            doc.DocumentType,
            doc.FileName
        };
    }

    // Tải xuống tài liệu xác minh.
    public async Task<PartnerDocument> Download(
        int uid,
        bool admin,
        int id)
    {
        var doc = await db.PartnerDocuments
            .AsNoTracking()
            .SingleOrDefaultAsync(d =>
                d.PartnerDocumentId == id);

        // Chỉ Admin hoặc người đã tải tài liệu lên
        // được phép tải xuống tài liệu.
        Require(
            doc != null &&
            (admin || doc.UploadedByUserId == uid),
            "Không tìm thấy tài liệu.",
            404);

        return doc!;
    }

    // =========================================================
    // NỘP VÀ HỦY HỒ SƠ
    // =========================================================

    // Kiểm tra điều kiện hồ sơ trước khi gửi Admin xét duyệt.
    public async Task<PartnerRequest> Submit(int uid, int id)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var r = await Request(id);

        Require(
            r.SubmittedByUserId == uid,
            "Chỉ người tạo được gửi hồ sơ.",
            403);

        Require(
            r.State is RequestState.Draft
                or RequestState.NeedsRevision,
            "Yêu cầu không ở trạng thái được nộp.");

        // Kiểm tra quyền sở hữu nếu yêu cầu liên quan đến cửa hàng.
        if (r.ShopId.HasValue)
            await Owner(uid, r.ShopId.Value);

        var docs = await db.PartnerDocuments
            .Where(d => d.PartnerRequestId == id)
            .Select(d => new
            {
                d.DocumentType,
                d.UploadedByUserId
            })
            .ToListAsync();

        // Kiểm tra một người dùng đã nộp loại tài liệu cụ thể hay chưa.
        bool Has(string type, int user)
            => docs.Any(d =>
                d.DocumentType == type &&
                d.UploadedByUserId == user);

        // Kiểm tra các giấy tờ bắt buộc theo từng loại yêu cầu.
        switch (r.Kind)
        {
            case RequestKind.ShopVerification:

                // Xác minh cửa hàng cần danh tính,
                // giấy đăng ký kinh doanh và ảnh cửa hàng.
                Require(
                    Has("identity", uid) &&
                    Has("business_license", uid) &&
                    Has("shop_photo", uid),
                    "Cần giấy tờ danh tính, đăng ký kinh doanh và ảnh cửa hàng.",
                    400);

                break;

            case RequestKind.TechnicianVerification:

                // Kỹ thuật viên phải có giấy tờ danh tính
                // và chứng chỉ hoặc minh chứng kinh nghiệm.
                Require(
                    Has("identity", uid) &&
                    (
                        Has("qualification", uid) ||
                        Has("experience", uid)
                    ),
                    "Cần danh tính và chứng chỉ hoặc minh chứng kinh nghiệm.",
                    400);

                // Yêu cầu ít nhất một chuyên môn đã đăng ký.
                Require(
                    await db.TechnicianSpecialization.AnyAsync(s =>
                        s.TechnicianId == r.TechnicianId),
                    "Cần ít nhất một chuyên môn.",
                    400);

                break;

            case RequestKind.TechnicianSpecialization:
                Require(await db.PartnerDocuments.AnyAsync(d => d.PartnerRequestId == id &&
                    d.UploadedByUserId == uid && (d.ContentType == "image/png" || d.ContentType == "image/jpeg")),
                    "Cần ảnh minh chứng chuyên môn.", 400);
                _ = ReadSpecialization(r);
                break;

            case RequestKind.Transfer:

                // Người nhận phải đồng ý trước khi nộp hồ sơ.
                Require(
                    r.RecipientUserId.HasValue &&
                    r.AcceptedAt.HasValue,
                    "Người nhận chưa đồng ý.");

                // Hai bên phải có giấy tờ bàn giao.
                // Chủ mới phải có danh tính và giấy đăng ký
                // kinh doanh hoặc giấy ủy quyền.
                Require(
                    Has("identity", r.RecipientUserId!.Value) &&
                    (
                        Has("business_license", r.RecipientUserId.Value) ||
                        Has("authorization", r.RecipientUserId.Value)
                    ) &&
                    Has("transfer_agreement", uid) &&
                    Has("transfer_agreement", r.RecipientUserId.Value),
                    "Hai bên nộp giấy tờ bàn giao; chủ mới nộp danh tính và đăng ký kinh doanh hoặc ủy quyền.",
                    400);

                break;

            case RequestKind.Closure:

                // Không kiểm tra thêm tài liệu đối với yêu cầu đóng cửa hàng.
                break;
        }

        r.SubmittedAt = Now;

        Record(r, uid, RequestState.PendingAdmin);

        await NotifyAdmins(r);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // Hủy yêu cầu đang trong quá trình xử lý.
    public async Task<PartnerRequest> Cancel(int uid, int id)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var r = await Request(id);

        Require(
            r.SubmittedByUserId == uid ||
            r.RecipientUserId == uid,
            "Không có quyền hủy.",
            403);

        Require(
            r.IsOpen,
            "Yêu cầu đã kết thúc.");

        // Nếu hủy yêu cầu đóng cửa hàng,
        // khôi phục trạng thái hoạt động trước đó.
        if (r.Kind == RequestKind.Closure)
            await RestoreShop(r);

        Record(r, uid, RequestState.Cancelled);

        // Thông báo cho các bên liên quan,
        // ngoại trừ người vừa thực hiện thao tác hủy.
        Notify(
            new[] { r.SubmittedByUserId }
                .Concat(
                    r.RecipientUserId.HasValue
                        ? new[] { r.RecipientUserId.Value }
                        : Array.Empty<int>())
                .Where(x => x != uid),
            "Yêu cầu đã hủy",
            $"Yêu cầu #{id} đã bị hủy.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // Khôi phục trạng thái cửa hàng trước khi yêu cầu đóng được tạo.
    private async Task RestoreShop(PartnerRequest r)
    {
        var s = await db.Shop.SingleAsync(s =>
            s.ShopId == r.ShopId);

        if (s.Status == (int)ShopStatus.Closing)
            s.Status = r.PreviousShopStatus ?? 2;
    }

    // =========================================================
    // KIỂM TRA NGHĨA VỤ CỬA HÀNG
    // =========================================================

    // Kiểm tra cửa hàng đã hoàn tất toàn bộ nghĩa vụ hay chưa
    // trước khi được phép chuyển nhượng hoặc đóng vĩnh viễn.
    private async Task EnsureSettled(int shopId)
    {
        // Kiểm tra khiếu nại chưa được giải quyết.
        Require(
            !await db.Complaints.AnyAsync(c =>
                c.ShopId == shopId &&
                c.IsOpen),
            "Còn khiếu nại chưa giải quyết.");

        // Kiểm tra các đề xuất danh mục đang chờ xử lý.
        Require(
            !await db.CatalogProposals.AnyAsync(c =>
                c.ShopId == shopId &&
                (c.State == 1 || c.State == 2)),
            "Còn đề xuất danh mục chưa giải quyết.");

        // Kiểm tra yêu cầu sửa chữa chưa hoàn tất.
        Require(
            !await db.RepairRequest.AnyAsync(r =>
                r.ShopId == shopId &&
                r.Status != 3 &&
                r.Status != 10 &&
                r.Status != 11),
            "Còn yêu cầu sửa chữa chưa hoàn tất.");

        // Kiểm tra hóa đơn chưa thanh toán hoặc chưa được xử lý.
        Require(
            !await db.Invoice.AnyAsync(i =>
                i.ShopId == shopId &&
                i.Status != 2),
            "Còn hóa đơn chưa thanh toán hoặc chưa xử lý.");

        // Kiểm tra giao dịch thanh toán đang xử lý.
        Require(
            !await db.Payment.AnyAsync(p =>
                p.Invoice.ShopId == shopId &&
                p.Status == 1),
            "Còn thanh toán đang xử lý.");

        // Kiểm tra các khoản phí nền tảng chưa được đối soát.
        Require(
            !await db.Invoice.AnyAsync(i =>
                i.ShopId == shopId &&
                i.PaidAt != null &&
                i.PlatformFee > 0 &&
                !db.PlatformFeeSettlements.Any(s =>
                    s.InvoiceId == i.InvoiceId)),
            "Còn phí nền tảng chưa đối soát.");

        // Sử dụng ngày hiện tại theo múi giờ Việt Nam.
        var today = DateOnly.FromDateTime(Now.AddHours(7));

        // Kiểm tra yêu cầu bảo hành đang được xử lý.
        Require(
            !await db.WarrantyRequest.AnyAsync(w =>
                w.Warranty.RepairRequest.ShopId == shopId &&
                w.Status >= 1 &&
                w.Status <= 4),
            "Còn yêu cầu bảo hành chưa giải quyết.");

        // Cửa hàng phải hoàn tất nghĩa vụ bảo hành
        // trước khi chuyển nhượng hoặc đóng cửa.
        Require(
            !await db.Warranty.AnyAsync(w =>
                w.RepairRequest.ShopId == shopId &&
                w.Status == 1 &&
                w.EndDate >= today),
            "Còn bảo hành đang hiệu lực; cần hoàn tất nghĩa vụ trước.");
    }

    // Thu hồi quyền của đội ngũ quản lý và kỹ thuật viên.
    // Sử dụng khi chuyển nhượng hoặc đóng cửa hàng.
    private async Task RemoveTeam(
        int shopId,
        int? keepManagerId)
    {
        var now = Now;

        // Thu hồi quyền của các thành viên cửa hàng,
        // ngoại trừ người có ManagerId được giữ lại.
        var members = await db.ShopMember
            .Where(m =>
                m.ShopId == shopId &&
                m.LeftAt == null &&
                m.ManagerId != keepManagerId)
            .ToListAsync();

        foreach (var m in members)
        {
            m.Status = ShopMemberStatus.Inactive;
            m.LeftAt = now;
        }

        var managerIds = members
            .Select(m => m.ManagerId)
            .ToList();

        var users = await db.ManagerProfile
            .Where(p => managerIds.Contains(p.ManagerId))
            .Select(p => p.UserId)
            .ToListAsync();

        // Ngừng liên kết toàn bộ kỹ thuật viên với cửa hàng.
        var links = await db.TechnicianShop
            .Where(t =>
                t.ShopId == shopId &&
                t.LeftAt == null)
            .ToListAsync();

        foreach (var link in links)
        {
            link.LeftAt = now;
            link.Status = TechnicianShopStatus.Inactive;
            link.IsPrimary = false;
        }

        var techIds = links
            .Select(l => l.TechnicianId)
            .ToList();

        users.AddRange(
            await db.TechnicianProfile
                .Where(t => techIds.Contains(t.TechnicianId))
                .Select(t => t.UserId)
                .ToListAsync());

        // Thu hồi quyền tham gia hội thoại sửa chữa của cửa hàng
        // đối với các quản lý và kỹ thuật viên đã bị thu hồi quyền.
        var conversations = await db.ConversationMember
            .Where(m =>
                m.LeftAt == null &&
                users.Contains(m.UserId) &&
                m.Conversation.RepairRequest != null &&
                m.Conversation.RepairRequest.ShopId == shopId)
            .ToListAsync();

        foreach (var m in conversations)
            m.LeftAt = now;

        // Hủy các lời mời kỹ thuật viên chưa được phản hồi.
        var invitations = await db.TechnicianShopInvitation
            .Where(i =>
                i.ShopId == shopId &&
                i.Status == TechnicianShopInvitationStatus.Pending)
            .ToListAsync();

        foreach (var i in invitations)
        {
            i.Status = TechnicianShopInvitationStatus.Cancelled;
            i.RespondedAt = now;
        }

        // Vô hiệu hóa các mã kích hoạt quản lý chưa được sử dụng.
        var activations = await db.ManagerActivations
            .Where(a =>
                a.ShopId == shopId &&
                a.UsedAt == null)
            .ToListAsync();

        foreach (var a in activations)
            a.UsedAt = now;

        await db.SaveChangesAsync();
    }

    // =========================================================
    // ADMIN XÉT DUYỆT YÊU CẦU
    // =========================================================

    // Xử lý các quyết định xét duyệt của Admin.
    public async Task<PartnerRequest> Review(
        int admin,
        int id,
        ReviewDto dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra tài khoản Admin đang hoạt động.
        Require(
            await db.User.AnyAsync(u =>
                u.UserId == admin &&
                u.RoleType == 4 &&
                u.Status == 1),
            "Không có quyền xét duyệt.",
            403);

        var r = await Request(id);

        Require(
            r.State == RequestState.PendingAdmin,
            "Yêu cầu không chờ xét duyệt.");

        // Các quyết định khác phê duyệt phải có lý do.
        Require(
            dto.Decision == "approve" ||
            !string.IsNullOrWhiteSpace(dto.Note),
            "Cần ghi rõ lý do.",
            400);

        r.ReviewedByUserId = admin;
        r.ReviewedAt = Now;
        r.ReviewNote = dto.Note?.Trim();

        if (dto.Decision == "reject")
        {
            // Từ chối yêu cầu.
            // Nếu là yêu cầu đóng cửa hàng thì khôi phục trạng thái cũ.
            if (r.Kind == RequestKind.Closure)
                await RestoreShop(r);

            Record(
                r,
                admin,
                RequestState.Rejected,
                r.ReviewNote);
        }
        else if (dto.Decision == "revise")
        {
            // Yêu cầu người nộp bổ sung hoặc chỉnh sửa hồ sơ.
            Record(
                r,
                admin,
                RequestState.NeedsRevision,
                r.ReviewNote);
        }
        else
        {
            // Xử lý nghiệp vụ theo từng loại yêu cầu.
            var shop = r.ShopId.HasValue
                ? await Owner(
                    r.SubmittedByUserId,
                    r.ShopId.Value)
                : null;

            switch (r.Kind)
            {
                // -------------------------------------------------
                // PHÊ DUYỆT XÁC MINH CỬA HÀNG
                // -------------------------------------------------

                case RequestKind.ShopVerification:

                    Require(
                        shop!.Status == (int)ShopStatus.Pending &&
                        !shop.IsVerified,
                        "Trạng thái cửa hàng đã thay đổi.");

                    shop.IsVerified = true;
                    shop.Status = (int)ShopStatus.Active;

                    break;

                // -------------------------------------------------
                // PHÊ DUYỆT XÁC MINH KỸ THUẬT VIÊN
                // -------------------------------------------------

                case RequestKind.TechnicianVerification:

                    var tech = await db.TechnicianProfile
                        .SingleAsync(t =>
                            t.TechnicianId == r.TechnicianId &&
                            t.UserId == r.SubmittedByUserId &&
                            t.User.Status == 1);

                    tech.IsVerified = true;

                    break;

                // -------------------------------------------------
                // PHÊ DUYỆT CẬP NHẬT CHUYÊN MÔN
                // -------------------------------------------------

                case RequestKind.TechnicianSpecialization:
                {
                    var proposal = ReadSpecialization(r);
                    var target = await db.TechnicianProfile.Include(t => t.TechnicianSpecialization)
                        .SingleOrDefaultAsync(t => t.TechnicianId == r.TechnicianId && t.UserId == r.SubmittedByUserId && t.User.Status == 1);
                    Require(target != null, "Hồ sơ kỹ thuật viên không còn hoạt động.");
                    var ids = proposal.Proposed.Select(s => s.ServiceId).ToHashSet();
                    var current = target!.TechnicianSpecialization.Select(s => s.ServiceId).ToHashSet();
                    Require(current.SetEquals(proposal.Previous.Select(s => s.ServiceId)), "Chuyên môn hiện tại đã thay đổi; cần gửi hồ sơ mới.");
                    Require(await db.Service.CountAsync(s => ids.Contains(s.ServiceId) && s.IsActive) == ids.Count,
                        "Có chuyên môn không còn hoạt động.");
                    var removed = current.Except(ids).ToList();
                    // Không gỡ chuyên môn trong khi kỹ thuật viên còn công việc chưa kết thúc.
                    if (removed.Count > 0)
                    {
                        Require(!await db.RepairAssignment.AnyAsync(a => a.TechnicianId == target.TechnicianId &&
                            (a.AssignmentStatus == 1 || a.AssignmentStatus == 2) &&
                            a.RepairRequest.Status != 3 && a.RepairRequest.Status != 10 && a.RepairRequest.Status != 11),
                            "Kỹ thuật viên còn công việc đang xử lý; chưa thể gỡ chuyên môn.");
                        Require(!await db.WarrantyRequest.AnyAsync(w => w.TechnicianId == target.TechnicianId &&
                            (w.Status == 2 || w.Status == 3 || w.Status == 4)),
                            "Kỹ thuật viên còn công việc bảo hành; chưa thể gỡ chuyên môn.");
                    }
                    db.TechnicianSpecialization.RemoveRange(target.TechnicianSpecialization.Where(s => removed.Contains(s.ServiceId)).ToList());
                    foreach (var serviceId in ids.Except(current))
                        db.TechnicianSpecialization.Add(new TechnicianSpecialization
                        { TechnicianId = target.TechnicianId, ServiceId = serviceId, CreatedAt = Now });
                    target.ExperienceYears = proposal.ExperienceYears;
                    target.Introduction = proposal.Introduction;
                    target.UpdatedAt = Now;
                    break;
                }

                // PHÊ DUYỆT CHUYỂN NHƯỢNG CỬA HÀNG
                case RequestKind.Transfer:

                    Require(
                        shop!.IsVerified &&
                        shop.Status is 1 or 2,
                        "Cửa hàng không còn đủ điều kiện.");

                    // Kiểm tra toàn bộ nghĩa vụ trước khi chuyển nhượng.
                    await EnsureSettled(shop.ShopId);

                    var next = await Partner(r.RecipientUserId!.Value);

                    // Đảm bảo email người nhận không thay đổi
                    // so với thông tin trong yêu cầu chuyển nhượng.
                    Require(
                        await db.User.AnyAsync(u =>
                            u.UserId == next.UserId &&
                            u.Email == r.RecipientEmail),
                        "Email người nhận đã thay đổi.");

                    // Thu hồi quyền của đội ngũ cũ,
                    // giữ lại thành viên tương ứng với chủ mới.
                    await RemoveTeam(
                        shop.ShopId,
                        next.ManagerId);

                    // Lưu việc thu hồi chủ cũ trước khi thiết lập chủ mới
                    // để không vi phạm chỉ mục duy nhất có điều kiện
                    // dành cho quyền sở hữu cửa hàng.
                    var existing = await db.ShopMember
                        .SingleOrDefaultAsync(m =>
                            m.ShopId == shop.ShopId &&
                            m.ManagerId == next.ManagerId &&
                            m.LeftAt == null);

                    if (existing != null)
                    {
                        existing.ShopRole = ShopRole.Owner;
                        existing.Status = ShopMemberStatus.Active;
                        existing.JoinedAt = Now;
                    }
                    else
                    {
                        db.ShopMember.Add(new ShopMember
                        {
                            ShopId = shop.ShopId,
                            ManagerId = next.ManagerId,
                            ShopRole = ShopRole.Owner,
                            Status = ShopMemberStatus.Active,
                            JoinedAt = Now,
                            CreatedAt = Now
                        });
                    }

                    // Chuyển quyền sở hữu sang đối tác mới.
                    shop.ManagerId = next.ManagerId;

                    // Xóa thông tin tài khoản ngân hàng của chủ cũ.
                    shop.BankBin = null;
                    shop.BankAccountNo = null;
                    shop.BankAccountName = null;

                    // Tạm ngừng hoạt động sau khi chuyển nhượng.
                    shop.Status = (int)ShopStatus.Inactive;

                    break;

                // -------------------------------------------------
                // PHÊ DUYỆT ĐÓNG CỬA HÀNG VĨNH VIỄN
                // -------------------------------------------------

                case RequestKind.Closure:

                    Require(
                        shop!.Status == (int)ShopStatus.Closing,
                        "Cửa hàng không còn ở trạng thái đóng.");

                    // Đảm bảo cửa hàng đã hoàn tất mọi nghĩa vụ.
                    await EnsureSettled(shop.ShopId);

                    // Thu hồi quyền của đội ngũ, giữ lại chủ cửa hàng.
                    await RemoveTeam(
                        shop.ShopId,
                        shop.ManagerId);

                    shop.Status = (int)ShopStatus.Closed;

                    break;
            }

            r.CompletedAt = Now;

            Record(
                r,
                admin,
                RequestState.Completed,
                r.ReviewNote);
        }

        // Thông báo kết quả xét duyệt cho các bên liên quan.
        Notify(
            new[] { r.SubmittedByUserId }
                .Concat(
                    r.RecipientUserId.HasValue
                        ? new[] { r.RecipientUserId.Value }
                        : Array.Empty<int>()),
            "Kết quả xét duyệt FixNear",
            $"Yêu cầu #{id}: {r.State}. Vào hồ sơ để xem chi tiết.");

        // Ghi nhật ký thao tác xét duyệt của Admin.
        db.AdminActionLogs.Add(new AdminActionLog
        {
            ActorUserId = admin,
            Action = "request:" + dto.Decision,
            EntityId = id,
            Note = r.ReviewNote,
            CreatedAt = Now
        });

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return r;
    }

    // =========================================================
    // QUẢN LÝ TRẠNG THÁI HOẠT ĐỘNG CỬA HÀNG
    // =========================================================

    // Cho phép chủ cửa hàng tạm ngừng hoặc mở lại hoạt động.
    public async Task<object> SetOperational(
        int uid,
        int shopId,
        bool active)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            shop.IsVerified &&
            shop.Status is 1 or 2,
            "Không thể thay đổi trạng thái cửa hàng.");

        // Không cho phép thay đổi trạng thái
        // khi cửa hàng đang có yêu cầu nghiệp vụ xử lý.
        Require(
            !await db.PartnerRequests.AnyAsync(r =>
                r.ShopId == shopId &&
                r.IsOpen),
            "Cửa hàng đang có yêu cầu xử lý.");

        // Cửa hàng phải có tài khoản ngân hàng trước khi mở lại.
        if (active)
        {
            Require(
                !string.IsNullOrWhiteSpace(shop.BankAccountNo),
                "Cần cấu hình tài khoản ngân hàng trước khi mở lại.");
        }

        // 1: Đang hoạt động.
        // 2: Tạm ngừng hoạt động.
        shop.Status = active ? 1 : 2;

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return new
        {
            shop.ShopId,
            shop.Status
        };
    }

    // =========================================================
    // HỖ TRỢ KÍCH HOẠT TÀI KHOẢN QUẢN LÝ
    // =========================================================

    // Tạo mã kích hoạt gồm 6 chữ số bằng bộ sinh số ngẫu nhiên bảo mật.
    private const string OwnerCodePrefix = "owner:";

    private string SetCode(ManagerActivation a, User u, bool ownerManaged = false)
    {
        var code = RandomNumberGenerator
            .GetInt32(0, 1000000)
            .ToString("D6");

        // Chỉ lưu mã đã băm, không lưu mã kích hoạt dưới dạng văn bản.
        a.CodeHash = new PasswordHasher<User>()
            .HashPassword(u, code);
        if (ownerManaged) a.CodeHash = OwnerCodePrefix + a.CodeHash;

        a.FailedAttempts = 0;

        // Mã kích hoạt có hiệu lực trong 5 phút.
        a.ExpiresAt = Now.AddMinutes(5);
        a.SentAt = Now;

        return code;
    }

    // Gửi mã kích hoạt tài khoản quản lý qua email.
    private async Task<bool> SendCode(
        string address,
        string code, bool ownerManaged = false)
    {
        try
        {
            if (ownerManaged) await email.SendOwnerManagerActivationAsync(address, code);
            else await email.SendManagerActivationAsync(address, code);
            logger.LogInformation("Manager activation accepted by SMTP for {Recipient}; OwnerManaged={OwnerManaged}", MaskActivationEmail(address), ownerManaged);

            return true;
        }
        catch (Exception ex)
        {
            logger.LogWarning("Manager activation email failed for {Recipient}: {ErrorType}", MaskActivationEmail(address), ex.GetType().Name);

            return false;
        }
    }

    private static string? MaskActivationEmail(string? address)
    {
        if (string.IsNullOrWhiteSpace(address)) return null;
        var at = address.LastIndexOf('@');
        return at > 0 ? address[..Math.Min(2, at)] + "***" + address[at..] : "***";
    }

    private async Task<string> OwnerActivationEmail(int uid)
    {
        var address = await db.User.Where(u => u.UserId == uid && u.Status == 1)
            .Select(u => u.Email).SingleOrDefaultAsync();
        Require(!string.IsNullOrWhiteSpace(address), "Chủ cửa hàng chưa có email để nhận mã xác nhận.", 400);
        return address!.Trim();
    }

    // =========================================================
    // TẠO TÀI KHOẢN QUẢN LÝ CỬA HÀNG
    // =========================================================

    // Chủ cửa hàng tạo tài khoản quản lý cho cửa hàng của mình.
    public async Task<object> CreateManager(
        int uid,
        int shopId,
        CreateManagerDto dto, bool ownerManaged = false)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            shop.IsVerified &&
            shop.Status is 1 or 2,
            "Cửa hàng chưa đủ điều kiện tạo quản lý.");

        Require(
            !await db.PartnerRequests.AnyAsync(r =>
                r.ShopId == shopId &&
                r.IsOpen),
            "Cửa hàng đang có yêu cầu xử lý.");

        var address = Normalize(dto.Email);
        var activationAddress = ownerManaged ? await OwnerActivationEmail(uid) : address;

        var phone = string.IsNullOrWhiteSpace(dto.Phone)
            ? null
            : dto.Phone.Trim();

        // Kiểm tra email và số điện thoại không bị trùng lặp.
        Require(
            !await db.User.AnyAsync(u =>
                u.Email == address ||
                (phone != null && u.Phone == phone)),
            "Email hoặc điện thoại đã được sử dụng.",
            400);

        // Tạo tài khoản ở trạng thái chưa kích hoạt.
        var user = new User
        {
            RoleType = 2,
            FullName = dto.FullName.Trim(),
            Email = address,
            Phone = phone,
            Status = 2,
            CreatedAt = Now
        };

        // Tạo mật khẩu ngẫu nhiên ban đầu và lưu dưới dạng hash.
        // Mật khẩu chính thức được thiết lập khi kích hoạt (chủ cửa hàng trên Web hoặc quản lý trên luồng API cũ).
        user.PasswordHash = new PasswordHasher<User>()
            .HashPassword(
                user,
                Convert.ToHexString(
                    RandomNumberGenerator.GetBytes(32)));

        db.User.Add(user);
        await db.SaveChangesAsync();

        // Tạo hồ sơ quản lý, không phải tài khoản đối tác.
        var p = new ManagerProfile
        {
            UserId = user.UserId,
            IsPartner = false,
            CreatedAt = Now
        };

        db.ManagerProfile.Add(p);
        await db.SaveChangesAsync();

        // Liên kết quản lý với cửa hàng được chủ sở hữu chỉ định.
        db.ShopMember.Add(new ShopMember
        {
            ManagerId = p.ManagerId,
            ShopId = shopId,
            ShopRole = ShopRole.Manager,
            Status = ShopMemberStatus.Active,
            JoinedAt = Now,
            CreatedAt = Now
        });

        // Tạo hồ sơ kích hoạt tài khoản.
        var activation = new ManagerActivation
        {
            UserId = user.UserId,
            ShopId = shopId
        };

        var code = SetCode(activation, user, ownerManaged);

        db.ManagerActivations.Add(activation);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        // Gửi mã kích hoạt sau khi dữ liệu đã được lưu thành công.
        var sent = await SendCode(activationAddress, code, ownerManaged);

        return new
        {
            user.UserId,
            p.ManagerId,
            shopId,
            emailSent = sent,
            recipientMasked = ownerManaged ? MaskActivationEmail(activationAddress) : null,
            recipientEmail = ownerManaged ? activationAddress : null,
            activationRequired = true
        };
    }

    // =========================================================
    // KHÔI PHỤC QUYỀN QUẢN LÝ
    // =========================================================

    // Bổ nhiệm lại quản lý từng làm việc tại cửa hàng.
    public async Task<object> RestoreManager(
        int uid,
        int shopId,
        int userId, bool ownerManaged = false)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);

        Require(
            shop.IsVerified &&
            shop.Status is 1 or 2,
            "Cửa hàng không đủ điều kiện.");

        Require(
            !await db.PartnerRequests.AnyAsync(r =>
                r.ShopId == shopId &&
                r.IsOpen),
            "Cửa hàng đang có yêu cầu xử lý.");

        // Tìm tài khoản quản lý còn hợp lệ và không phải đối tác.
        var p = await db.ManagerProfile
            .Include(p => p.User)
            .SingleOrDefaultAsync(p =>
                p.UserId == userId &&
                !p.IsPartner &&
                p.User.RoleType == 2 &&
                (p.User.Status == 1 || p.User.Status == 2));

        // Chỉ được bổ nhiệm lại quản lý từng thuộc cửa hàng này.
        Require(
            p != null &&
            await db.ShopMember.AnyAsync(m =>
                m.ShopId == shopId &&
                m.ManagerId == p.ManagerId &&
                m.ShopRole == ShopRole.Manager &&
                m.LeftAt != null),
            "Chỉ bổ nhiệm lại quản lý từng thuộc chính cửa hàng này.",
            403);

        // Quản lý không được có phân công chưa kết thúc.
        Require(
            !await db.ShopMember.AnyAsync(m =>
                m.ManagerId == p!.ManagerId &&
                m.LeftAt == null),
            "Quản lý đã được phân công.");

        // Tạo phân công mới để giữ lại lịch sử làm việc trước đó.
        db.ShopMember.Add(new ShopMember
        {
            ShopId = shopId,
            ManagerId = p!.ManagerId,
            ShopRole = ShopRole.Manager,
            Status = ShopMemberStatus.Active,
            JoinedAt = Now,
            CreatedAt = Now
        });

        string? code = null;
        string? activationAddress = null;

        // Nếu tài khoản chưa kích hoạt thì cấp lại mã kích hoạt.
        if (p.User.Status == 2)
        {
            var a = await db.ManagerActivations
                .SingleOrDefaultAsync(a =>
                    a.UserId == userId);

            Require(
                a != null,
                "Tài khoản chưa có hồ sơ kích hoạt.");

            a!.ShopId = shopId;
            a.UsedAt = null;

            activationAddress = ownerManaged ? await OwnerActivationEmail(uid) : p.User.Email;
            code = SetCode(a, p.User, ownerManaged);
        }

        await db.SaveChangesAsync();

        // Đồng bộ quyền tham gia hội thoại của quản lý
        // sau khi được bổ nhiệm lại.
        await new FixNear.Features.Shops.Services.ShopService(db)
            .SyncConversationManagersAsync(shopId, Now);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return new
        {
            userId,
            shopId,
            activationRequired = code != null,
            recipientMasked = ownerManaged ? MaskActivationEmail(activationAddress) : null,
            recipientEmail = ownerManaged ? activationAddress : null,
            emailSent = code == null ||
                        await SendCode(activationAddress!, code, ownerManaged)
        };
    }

    // =========================================================
    // GỬI LẠI MÃ KÍCH HOẠT QUẢN LÝ
    // =========================================================

    // Chủ cửa hàng yêu cầu gửi lại mã kích hoạt cho quản lý.
    public async Task<object> ResendManager(
        int uid,
        int shopId,
        int userId, bool ownerManaged = false)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var shop = await Owner(uid, shopId);
        if (ownerManaged) Require(shop.IsVerified && shop.Status is 1 or 2, "Cửa hàng chưa đủ điều kiện kích hoạt quản lý.");

        var a = await db.ManagerActivations
            .SingleOrDefaultAsync(a =>
                a.UserId == userId &&
                a.ShopId == shopId &&
                a.UsedAt == null);

        Require(
            a != null,
            "Không còn yêu cầu kích hoạt.",
            404);

        // Giới hạn gửi lại mã kích hoạt, tối thiểu 60 giây mỗi lần.
        Require(
            a!.SentAt.AddMinutes(1) <= Now,
            "Vui lòng chờ 60 giây.",
            429);

        var u = await db.User.SingleOrDefaultAsync(u =>
            u.UserId == userId && u.RoleType == 2 && u.Status == 2 &&
            u.ManagerProfile != null && !u.ManagerProfile.IsPartner);
        Require(u != null, "Tài khoản không còn chờ kích hoạt.", 400);

        // Kiểm tra người quản lý vẫn còn được phân công tại cửa hàng.
        Require(
            await db.ShopMember.AnyAsync(m =>
                m.ShopId == shopId &&
                m.Manager.UserId == userId &&
                m.Status == ShopMemberStatus.Active &&
                m.LeftAt == null &&
                m.ShopRole == ShopRole.Manager),
            "Quyền quản lý đã bị thu hồi.");

        // Tạo mã mới và thay thế mã kích hoạt trước đó.
        var activationAddress = ownerManaged ? await OwnerActivationEmail(uid) : u!.Email!;
        var code = SetCode(a, u!, ownerManaged);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return new
        {
            emailSent = await SendCode(activationAddress, code, ownerManaged),
            recipientMasked = ownerManaged ? MaskActivationEmail(activationAddress) : null,
            recipientEmail = ownerManaged ? activationAddress : null
        };
    }

    // =========================================================
    // KÍCH HOẠT TÀI KHOẢN QUẢN LÝ
    // =========================================================

    // Quản lý xác thực mã kích hoạt và thiết lập mật khẩu.
    public Task<object> ActivateManager(ActivateManagerDto dto)
        => ActivateManagerCore(dto.Email, dto.Code, dto.Password);

    public Task<object> ActivateManagerForOwner(int uid, int shopId, int userId, OwnerActivateManagerDto dto)
        => ActivateManagerCore(null, dto.Code, dto.Password, uid, shopId, userId);

    private async Task<object> ActivateManagerCore(string? address, string code, string password,
        int? ownerUid = null, int? shopId = null, int? userId = null)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        if (ownerUid.HasValue)
        {
            var shop = await Owner(ownerUid.Value, shopId!.Value);
            Require(shop.IsVerified && shop.Status is 1 or 2,
                "Cửa hàng chưa đủ điều kiện kích hoạt quản lý.");
        }
        var normalizedAddress = address == null ? null : Normalize(address);
        // Chỉ xử lý tài khoản quản lý chưa được kích hoạt.
        var u = await db.User.SingleOrDefaultAsync(u =>
            (ownerUid.HasValue ? u.UserId == userId : u.Email == normalizedAddress) &&
            u.RoleType == 2 &&
            u.Status == 2 &&
            u.ManagerProfile != null &&
            !u.ManagerProfile.IsPartner);

        Require(
            u != null,
            "Mã kích hoạt không hợp lệ.",
            400);

        var a = await db.ManagerActivations
            .SingleOrDefaultAsync(a =>
                a.UserId == u!.UserId);

        // Kiểm tra mã kích hoạt:
        // - Có tồn tại.
        // - Chưa được sử dụng.
        // - Chưa hết hạn.
        // - Chưa nhập sai từ 5 lần trở lên.
        Require(
            a != null &&
            a.UsedAt == null &&
            a.ExpiresAt > Now &&
            a.FailedAttempts < 5,
            "Mã kích hoạt không hợp lệ hoặc đã hết hạn.",
            400);

        // Mã Web dành cho chủ cửa hàng không thể dùng ở API kích hoạt công khai cũ.
        Require(a!.CodeHash.StartsWith(OwnerCodePrefix, StringComparison.Ordinal) == ownerUid.HasValue,
            "Hãy yêu cầu chủ cửa hàng gửi mã kích hoạt phù hợp.", 400);
        if (ownerUid.HasValue)
            Require(a.ShopId == shopId, "Tài khoản không thuộc cửa hàng này.", 403);
        var codeHash = ownerUid.HasValue ? a.CodeHash[OwnerCodePrefix.Length..] : a.CodeHash;

        // Kiểm tra quyền quản lý vẫn còn hiệu lực
        // và cửa hàng chưa đóng vĩnh viễn.
        Require(
            await db.ShopMember.AnyAsync(m =>
                m.ShopId == a!.ShopId &&
                m.Manager.UserId == u!.UserId &&
                m.LeftAt == null &&
                m.Status == ShopMemberStatus.Active &&
                m.ShopRole == ShopRole.Manager &&
                m.Shop.Status != 6),
            "Quyền quản lý đã bị thu hồi.",
            400);

        var hasher = new PasswordHasher<User>();

        // Đối chiếu mã kích hoạt với mã hash được lưu trong database.
        if (hasher.VerifyHashedPassword(
                u!,
                codeHash,
                code) == PasswordVerificationResult.Failed)
        {
            // Tăng số lần nhập sai và lưu trước khi trả về lỗi.
            // Commit để số lần nhập sai không bị rollback.
            a.FailedAttempts++;

            await db.SaveChangesAsync();
            await tx.CommitAsync();

            throw new WorkflowException(
                "Mã kích hoạt không hợp lệ.",
                400);
        }

        // Thiết lập mật khẩu chính thức cho tài khoản.
        u!.PasswordHash = hasher.HashPassword(
            u,
            password);

        // Chuyển tài khoản sang trạng thái hoạt động.
        u.Status = 1;

        // Đánh dấu mã kích hoạt đã được sử dụng.
        a.UsedAt = Now;

        await db.SaveChangesAsync();

        // Đồng bộ quyền tham gia hội thoại sau khi kích hoạt thành công.
        await new FixNear.Features.Shops.Services.ShopService(db)
            .SyncConversationManagersAsync(a.ShopId, Now);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return new
        {
            message = "Kích hoạt thành công."
        };
    }
}
