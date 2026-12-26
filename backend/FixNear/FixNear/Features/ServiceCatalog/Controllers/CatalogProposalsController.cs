using FixNear.Infrastructure.Security;
using FixNear.Features.ServiceCatalog.DTOs;
using System.ComponentModel.DataAnnotations;
using System.Data;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.ServiceCatalog;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.ServiceCatalog.Controllers;

[ApiController]
[Authorize(Roles = "2,4")]
[Route("api/catalog-proposals")]
public sealed class CatalogProposalsController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // CÁC HÀM HỖ TRỢ
    // =========================================================

    // Xác định phạm vi đề xuất danh mục mà người dùng được truy cập.
    private IQueryable<CatalogProposal> Scope()
    {
        // Admin được phép truy cập toàn bộ đề xuất.
        if (User.IsInRole("4"))
            return db.CatalogProposals;

        // Đối tác hoặc quản lý chỉ được truy cập đề xuất
        // thuộc cửa hàng mình quản lý và được tạo kể từ khi tham gia.
        var shops = Access.Shops(db, User.UserId());

        return db.CatalogProposals.Where(p =>
            shops.Any(m =>
                m.ShopId == p.ShopId &&
                p.CreatedAt >= m.JoinedAt));
    }

    // Kiểm tra tính hợp lệ của dữ liệu đề xuất.
    //
    // Quy ước loại đề xuất:
    // 1: Dịch vụ sửa chữa.
    // 2: Hạng mục sửa chữa.
    // 3: Linh kiện sửa chữa.
    //
    // Dịch vụ phải thuộc nhóm dịch vụ đang hoạt động.
    // Hạng mục và linh kiện phải có mã, không sử dụng CategoryId.
    // Giá đề xuất không được âm và có tối đa 2 chữ số thập phân.
    private async Task<bool> Valid(ProposalInput d)
    {
        // Người đề xuất không thao tác với mã danh mục nội bộ; admin quản lý mã khi duyệt.
        if (!User.IsInRole("4")) d.Code = d.Kind == 1 ? null : "P-" + Guid.NewGuid().ToString("N")[..12].ToUpperInvariant();
        return d.Kind is >= 1 and <= 3 &&
           !string.IsNullOrWhiteSpace(d.Name) &&
           !string.IsNullOrWhiteSpace(d.Description) &&
           d.SuggestedPrice >= 0 &&
           d.SuggestedPrice <= 9999999999999999.99m &&
           decimal.Round(d.SuggestedPrice, 2) == d.SuggestedPrice &&
           (
               d.Kind == 1
                   ? d.CategoryId.HasValue &&
                     await db.ServiceCategory.AnyAsync(c =>
                         c.ServiceCategoryId == d.CategoryId &&
                         c.IsActive)
                   : d.CategoryId == null &&
                     !string.IsNullOrWhiteSpace(d.Code)
           );
    }

    // Ánh xạ dữ liệu từ DTO vào đối tượng CatalogProposal.
    // Dùng chung khi tạo mới và chỉnh sửa đề xuất.
    private static void Apply(
        CatalogProposal p,
        ProposalInput d)
    {
        p.Kind = d.Kind;
        p.CategoryId = d.CategoryId;
        p.Name = d.Name.Trim();

        // Dịch vụ không sử dụng mã Code.
        p.Code = d.Kind == 1
            ? null
            : d.Code?.Trim();

        p.Unit = d.Unit?.Trim();
        p.Description = d.Description.Trim();
        p.SuggestedPrice = d.SuggestedPrice;
    }

    // Ghi lại lịch sử thay đổi trạng thái và thao tác trên đề xuất.
    private void Event(
        CatalogProposal p,
        string note)
        => db.CatalogProposalEvents.Add(new CatalogProposalEvent
        {
            ProposalId = p.Id,
            ActorUserId = User.UserId(),
            State = p.State,
            Note = note,
            CreatedAt = DateTime.UtcNow
        });

    // =========================================================
    // TẠO ĐỀ XUẤT DANH MỤC
    // =========================================================

    // Đối tác hoặc quản lý gửi đề xuất bổ sung dịch vụ,
    // hạng mục sửa chữa hoặc linh kiện vào danh mục hệ thống.
    [HttpPost("shops/{shopId:int}")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Create(
        int shopId,
        ProposalInput dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra quyền thực hiện nghiệp vụ tại cửa hàng.
        if (!await Access.CanOperate(db, User.UserId(), shopId))
            return NotFound();

        // Kiểm tra dữ liệu đề xuất trước khi lưu.
        if (!await Valid(dto))
            return BadRequest();

        // Không cho phép tạo đề xuất tương tự nếu cửa hàng
        // đã có đề xuất cùng loại, cùng tên đang chờ duyệt
        // hoặc đang được yêu cầu chỉnh sửa.
        if (await db.CatalogProposals.AnyAsync(p =>
                p.ShopId == shopId &&
                p.Kind == dto.Kind &&
                p.Name == dto.Name.Trim() &&
                (p.State == 1 || p.State == 2)))
        {
            return Conflict(new
            {
                message = "Đã có đề xuất tương tự."
            });
        }

        // Khởi tạo đề xuất ở trạng thái chờ Admin xét duyệt.
        var p = new CatalogProposal
        {
            ShopId = shopId,
            SubmittedByUserId = User.UserId(),
            State = 1,
            CreatedAt = DateTime.UtcNow
        };

        Apply(p, dto);

        db.CatalogProposals.Add(p);

        // Lưu trước để lấy ID phục vụ ghi lịch sử đề xuất.
        await db.SaveChangesAsync();

        Event(p, "Nộp đề xuất");

        // Thông báo cho toàn bộ Admin đang hoạt động.
        await Access.Notify(
            db,
            await db.User
                .Where(u =>
                    u.RoleType == 4 &&
                    u.Status == 1)
                .Select(u => u.UserId)
                .ToListAsync(),
            "Đề xuất danh mục",
            "Có đề xuất danh mục mới.");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(p);
    }

    // =========================================================
    // LẤY DANH SÁCH ĐỀ XUẤT
    // =========================================================

    // Lấy danh sách đề xuất theo phạm vi quyền truy cập.
    // Hỗ trợ phân trang, lọc theo cửa hàng, loại và trạng thái.
    [HttpGet]
    public async Task<IActionResult> List(
        int? shopId = null,
        int? kind = null,
        int? state = null,
        int page = 1,
        int pageSize = 20)
    {
        // Chuẩn hóa tham số phân trang.
        (page, pageSize) = Access.Page(page, pageSize);

        var q = Scope().AsNoTracking();

        // Lọc theo cửa hàng.
        if (shopId.HasValue)
            q = q.Where(p => p.ShopId == shopId);

        // Lọc theo loại đề xuất.
        if (kind.HasValue)
            q = q.Where(p => p.Kind == kind);

        // Lọc theo trạng thái xử lý.
        if (state.HasValue)
            q = q.Where(p => p.State == state);

        return Ok(new
        {
            page,
            pageSize,

            total = await q.CountAsync(),

            // Sắp xếp đề xuất theo ID giảm dần và phân trang.
            items = await q
                .OrderByDescending(p => p.Id)
                .Skip((page - 1) * pageSize)
                .Take(pageSize)
                .ToListAsync()
        });
    }

    // =========================================================
    // XEM CHI TIẾT ĐỀ XUẤT
    // =========================================================

    // Lấy thông tin chi tiết đề xuất và lịch sử xử lý.
    [HttpGet("{id:int}")]
    public async Task<IActionResult> Detail(int id)
    {
        // Chỉ lấy đề xuất thuộc phạm vi quyền của người dùng.
        var p = await Scope()
            .AsNoTracking()
            .SingleOrDefaultAsync(p => p.Id == id);

        if (p == null)
            return NotFound();

        return Ok(new
        {
            proposal = p,

            // Lấy lịch sử thao tác theo thứ tự ID tăng dần.
            events = await db.CatalogProposalEvents
                .AsNoTracking()
                .Where(e => e.ProposalId == id)
                .OrderBy(e => e.Id)
                .ToListAsync()
        });
    }

    // =========================================================
    // CHỈNH SỬA VÀ NỘP LẠI ĐỀ XUẤT
    // =========================================================

    // Đối tác hoặc quản lý chỉnh sửa đề xuất
    // khi Admin yêu cầu bổ sung thông tin.
    [HttpPut("{id:int}")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Revise(
        int id,
        ProposalInput dto)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var p = await Scope()
            .SingleOrDefaultAsync(p => p.Id == id);

        // Kiểm tra đề xuất tồn tại và quyền thực hiện nghiệp vụ.
        if (p == null ||
            !await Access.CanOperate(db, User.UserId(), p.ShopId))
        {
            return NotFound();
        }

        // Chỉ cho phép chỉnh sửa khi đề xuất có trạng thái 2
        // (Admin yêu cầu chỉnh sửa hoặc bổ sung).
        if (p.State != 2)
            return Conflict();

        // Kiểm tra dữ liệu mới hợp lệ.
        // Không cho phép thay đổi loại đề xuất ban đầu.
        if (!await Valid(dto) || dto.Kind != p.Kind)
            return BadRequest();

        // Cập nhật nội dung đề xuất.
        Apply(p, dto);

        // Chuyển lại trạng thái chờ Admin xét duyệt.
        p.State = 1;

        Event(p, "Nộp lại đề xuất");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(p);
    }

    // =========================================================
    // HỦY ĐỀ XUẤT
    // =========================================================

    // Đối tác hoặc quản lý hủy đề xuất chưa hoàn tất xử lý.
    [HttpPost("{id:int}/cancel")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> Cancel(int id)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var p = await Scope()
            .SingleOrDefaultAsync(p => p.Id == id);

        if (p == null)
            return NotFound();

        // Chỉ cho phép hủy đề xuất đang chờ xét duyệt
        // hoặc đang được yêu cầu chỉnh sửa.
        if (p.State is not (1 or 2))
            return Conflict();

        // Trạng thái 5: Đã hủy.
        // Giữ lại bản ghi để phục vụ tra cứu lịch sử.
        p.State = 5;

        Event(p, "Hủy đề xuất");

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return NoContent();
    }

    // =========================================================
    // ADMIN XÉT DUYỆT ĐỀ XUẤT DANH MỤC
    // =========================================================

    // Admin xử lý đề xuất theo các trạng thái:
    // 2: Yêu cầu chỉnh sửa hoặc bổ sung.
    // 3: Phê duyệt.
    // 4: Từ chối.
    //
    // Khi phê duyệt, Admin có thể:
    // - Liên kết đề xuất với một mục danh mục đã tồn tại.
    // - Tạo mới dữ liệu trong danh mục hệ thống.
    [HttpPost("{id:int}/review")]
    [Authorize(Roles = "4")]
    public async Task<IActionResult> Review(
        int id,
        ProposalReview dto)
    {
        // Kiểm tra trạng thái xét duyệt hợp lệ.
        // Admin bắt buộc phải nhập nội dung ghi chú.
        if (dto.State is not (2 or 3 or 4) ||
            string.IsNullOrWhiteSpace(dto.Note))
        {
            return BadRequest();
        }

        // Sử dụng transaction Serializable để hạn chế
        // xung đột dữ liệu khi nhiều Admin xét duyệt đồng thời.
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var p = await db.CatalogProposals
            .SingleOrDefaultAsync(p => p.Id == id);

        if (p == null)
            return NotFound();

        // Chỉ xử lý đề xuất đang chờ xét duyệt.
        if (p.State != 1)
            return Conflict();

        var now = DateTime.UtcNow;

        // =====================================================
        // XỬ LÝ KHI ADMIN PHÊ DUYỆT ĐỀ XUẤT
        // =====================================================

        if (dto.State == 3)
        {
            // Cửa hàng phải được xác minh và có trạng thái
            // đang hoạt động hoặc tạm ngừng hoạt động.
            if (!await db.Shop.AnyAsync(s =>
                    s.ShopId == p.ShopId &&
                    s.IsVerified &&
                    (s.Status == 1 || s.Status == 2)))
            {
                return Conflict(new
                {
                    message = "Shop không đủ điều kiện."
                });
            }

            // Nếu đề xuất là dịch vụ, kiểm tra nhóm dịch vụ
            // tương ứng vẫn còn hoạt động.
            if (p.Kind == 1 &&
                !await db.ServiceCategory.AnyAsync(c =>
                    c.ServiceCategoryId == p.CategoryId &&
                    c.IsActive))
            {
                return Conflict(new
                {
                    message = "Danh mục không còn hoạt động."
                });
            }

            // =================================================
            // LIÊN KẾT VỚI DANH MỤC ĐÃ TỒN TẠI
            // =================================================

            // Nếu Admin cung cấp ExistingCatalogId thì sử dụng
            // mục danh mục đã có thay vì tạo bản ghi mới.
            if (dto.ExistingCatalogId is int existing)
            {
                // Kiểm tra mục danh mục tồn tại, đúng loại
                // và đang hoạt động.
                bool ok = p.Kind switch
                {
                    // Dịch vụ phải thuộc đúng nhóm dịch vụ đề xuất.
                    1 => await db.Service.AnyAsync(x =>
                        x.ServiceId == existing &&
                        x.IsActive &&
                        x.CategoryId == p.CategoryId),

                    // Hạng mục sửa chữa.
                    2 => await db.RepairItem.AnyAsync(x =>
                        x.RepairItemId == existing &&
                        x.IsActive),

                    // Linh kiện sửa chữa.
                    3 => await db.RepairPart.AnyAsync(x =>
                        x.RepairPartId == existing &&
                        x.IsActive),

                    _ => false
                };

                if (!ok)
                {
                    return BadRequest(new
                    {
                        message = "Mục danh mục không hợp lệ."
                    });
                }

                // Lưu ID danh mục được liên kết vào đề xuất.
                p.CatalogId = existing;
            }

            // =================================================
            // TẠO MỚI DỊCH VỤ SỬA CHỮA
            // =================================================

            else if (p.Kind == 1)
            {
                // Không tạo dịch vụ trùng tên trong cùng nhóm.
                // Nếu dịch vụ đã tồn tại, Admin cần chọn ID hiện có.
                if (await db.Service.AnyAsync(x =>
                        x.CategoryId == p.CategoryId &&
                        x.ServiceName == p.Name))
                {
                    return Conflict(new
                    {
                        message = "Dịch vụ đã tồn tại; chọn existingCatalogId."
                    });
                }

                var x = new Service
                {
                    CategoryId = p.CategoryId!.Value,
                    ServiceName = p.Name,
                    Description = p.Description,
                    IsActive = true,
                    CreatedAt = now
                };

                db.Service.Add(x);

                // Lưu dịch vụ trước để lấy ID vừa được tạo.
                await db.SaveChangesAsync();

                p.CatalogId = x.ServiceId;
            }

            // =================================================
            // TẠO MỚI HẠNG MỤC SỬA CHỮA
            // =================================================

            else if (p.Kind == 2)
            {
                // Không cho phép tạo hạng mục trùng mã hoặc tên.
                if (await db.RepairItem.AnyAsync(x =>
                        x.ItemCode == p.Code ||
                        x.ItemName == p.Name))
                {
                    return Conflict(new
                    {
                        message = "Hạng mục đã tồn tại."
                    });
                }

                var x = new RepairItem
                {
                    ItemCode = p.Code!,
                    ItemName = p.Name,
                    Description = p.Description,
                    Unit = p.Unit,

                    // Sử dụng giá đề xuất làm giá mặc định.
                    DefaultPrice = p.SuggestedPrice,

                    IsActive = true,
                    CreatedAt = now
                };

                db.RepairItem.Add(x);

                await db.SaveChangesAsync();

                // Liên kết đề xuất với hạng mục vừa được tạo.
                p.CatalogId = x.RepairItemId;
            }

            // =================================================
            // TẠO MỚI LINH KIỆN SỬA CHỮA
            // =================================================

            else if (p.Kind == 3)
            {
                // Không cho phép tạo linh kiện trùng mã hoặc tên.
                if (await db.RepairPart.AnyAsync(x =>
                        x.PartCode == p.Code ||
                        x.PartName == p.Name))
                {
                    return Conflict(new
                    {
                        message = "Linh kiện đã tồn tại."
                    });
                }

                var x = new RepairPart
                {
                    PartCode = p.Code!,
                    PartName = p.Name,
                    Description = p.Description,
                    Unit = p.Unit,

                    // Sử dụng giá đề xuất làm giá hiện tại của linh kiện.
                    CurrentPrice = p.SuggestedPrice,

                    IsActive = true,
                    CreatedAt = now
                };

                db.RepairPart.Add(x);

                await db.SaveChangesAsync();

                // Liên kết đề xuất với linh kiện vừa được tạo.
                p.CatalogId = x.RepairPartId;
            }

            // Lưu ý: Việc phê duyệt chỉ tạo hoặc liên kết
            // danh mục chung của hệ thống, chưa tự động thêm
            // dịch vụ, hạng mục hoặc linh kiện vào bảng giá của Shop.
        }

        // =====================================================
        // CẬP NHẬT KẾT QUẢ XÉT DUYỆT
        // =====================================================

        // Lưu trạng thái, thời gian, người xét duyệt và ghi chú.
        p.State = dto.State;
        p.ReviewedAt = now;
        p.ReviewedByUserId = User.UserId();
        p.ReviewNote = dto.Note.Trim();

        // Ghi lịch sử xét duyệt đề xuất.
        Event(p, p.ReviewNote);

        // Thông báo kết quả cho người dùng thuộc cửa hàng.
        await Access.Notify(
            db,
            await Access.ShopUsers(db, p.ShopId),
            "Kết quả đề xuất danh mục",
            "Admin đã xử lý đề xuất. Xem kết quả trong FixNear.");

        // Lưu toàn bộ thay đổi và hoàn tất transaction.
        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(p);
    }
}