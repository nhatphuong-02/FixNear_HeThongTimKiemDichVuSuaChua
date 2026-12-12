using FixNear.Features.ServiceCatalog.DTOs;
using System.Security.Claims;
using FixNear.Domain.Models.Partners;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.ServiceCatalog;
using FixNear.Features.Partners.DTOs;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.ServiceCatalog.Controllers;

[ApiController]
[Authorize(Roles = "4")]
[Route("api/admin/catalog")]
public sealed class AdminCatalogController(
    FixNearDbContext db,
    ILogger<AdminCatalogController> logger) : ControllerBase
{
    // =========================================================
    // LẤY DANH SÁCH DANH MỤC HỆ THỐNG
    // =========================================================

    // Admin xem danh sách dữ liệu danh mục theo từng loại:
    // - categories: Nhóm dịch vụ.
    // - services: Dịch vụ sửa chữa.
    // - items: Hạng mục sửa chữa.
    // - parts: Linh kiện sửa chữa.
    //
    // Hỗ trợ tìm kiếm theo từ khóa và phân trang.
    // Mỗi trang chứa tối đa 30 bản ghi.
    [HttpGet("{kind}")]
    public async Task<IActionResult> List(
        string kind,
        int page = 1,
        string? keyword = null)
    {
        // Chuẩn hóa tham số phân trang và từ khóa tìm kiếm.
        page = Math.Clamp(page, 1, 100000);
        keyword = keyword?.Trim() ?? "";

        switch (kind)
        {
            // -------------------------------------------------
            // DANH SÁCH NHÓM DỊCH VỤ
            // -------------------------------------------------

            case "categories":
                return Ok(await db.ServiceCategory
                    .AsNoTracking()
                    .Where(x =>
                        x.CategoryName.Contains(keyword))
                    .OrderBy(x => x.ServiceCategoryId)
                    .Skip((page - 1) * 30)
                    .Take(30)
                    .Select(x => new
                    {
                        id = x.ServiceCategoryId,
                        name = x.CategoryName,
                        x.Description,
                        x.IsActive
                    })
                    .ToListAsync());

            // -------------------------------------------------
            // DANH SÁCH DỊCH VỤ SỬA CHỮA
            // -------------------------------------------------

            case "services":
                return Ok(await db.Service
                    .AsNoTracking()
                    .Where(x =>
                        x.ServiceName.Contains(keyword))
                    .OrderBy(x => x.ServiceId)
                    .Skip((page - 1) * 30)
                    .Take(30)
                    .Select(x => new
                    {
                        id = x.ServiceId,
                        name = x.ServiceName,
                        x.CategoryId,
                        x.Description,
                        x.IsActive
                    })
                    .ToListAsync());

            // -------------------------------------------------
            // DANH SÁCH HẠNG MỤC SỬA CHỮA
            // -------------------------------------------------

            // Hỗ trợ tìm kiếm theo tên hoặc mã hạng mục.
            case "items":
                return Ok(await db.RepairItem
                    .AsNoTracking()
                    .Where(x =>
                        x.ItemName.Contains(keyword) ||
                        x.ItemCode.Contains(keyword))
                    .OrderBy(x => x.RepairItemId)
                    .Skip((page - 1) * 30)
                    .Take(30)
                    .Select(x => new
                    {
                        id = x.RepairItemId,
                        name = x.ItemName,
                        code = x.ItemCode,
                        price = x.DefaultPrice,
                        x.Unit,
                        x.Description,
                        x.IsActive
                    })
                    .ToListAsync());

            // -------------------------------------------------
            // DANH SÁCH LINH KIỆN SỬA CHỮA
            // -------------------------------------------------

            // Hỗ trợ tìm kiếm theo tên hoặc mã linh kiện.
            case "parts":
                return Ok(await db.RepairPart
                    .AsNoTracking()
                    .Where(x =>
                        x.PartName.Contains(keyword) ||
                        x.PartCode.Contains(keyword))
                    .OrderBy(x => x.RepairPartId)
                    .Skip((page - 1) * 30)
                    .Take(30)
                    .Select(x => new
                    {
                        id = x.RepairPartId,
                        name = x.PartName,
                        code = x.PartCode,
                        price = x.CurrentPrice,
                        x.Unit,
                        x.Description,
                        x.IsActive
                    })
                    .ToListAsync());

            // Loại danh mục không được hệ thống hỗ trợ.
            default:
                return NotFound();
        }
    }

    // =========================================================
    // TẠO MỚI DANH MỤC
    // =========================================================

    // Admin tạo mới dữ liệu danh mục theo loại được chỉ định.
    // Truyền id = 0 để xác định thao tác thêm mới.
    [HttpPost("{kind}")]
    public Task<IActionResult> Create(
        string kind,
        CatalogDto dto)
        => Save(kind, dto, 0);

    // =========================================================
    // CẬP NHẬT DANH MỤC
    // =========================================================

    // Admin chỉnh sửa dữ liệu danh mục đã tồn tại.
    // ID của bản ghi cần cập nhật phải lớn hơn 0.
    [HttpPut("{kind}/{id:int}")]
    public Task<IActionResult> Update(
        string kind,
        int id,
        CatalogDto dto)
        => id > 0
            ? Save(kind, dto, id)
            : Task.FromResult<IActionResult>(BadRequest());

    // =========================================================
    // XỬ LÝ CHUNG THÊM VÀ CẬP NHẬT DANH MỤC
    // =========================================================

    // Hàm xử lý chung cho các thao tác thêm mới và cập nhật.
    // id = 0: Tạo bản ghi mới.
    // id > 0: Cập nhật bản ghi hiện có.
    private async Task<IActionResult> Save(
        string kind,
        CatalogDto dto,
        int id)
    {
        // Kiểm tra ID và tên danh mục hợp lệ.
        if (id < 0 || string.IsNullOrWhiteSpace(dto.Name))
            return BadRequest();

        // Hạng mục sửa chữa và linh kiện bắt buộc phải có mã.
        if ((kind is "items" or "parts") &&
            string.IsNullOrWhiteSpace(dto.Code))
        {
            return BadRequest(new
            {
                message = "Cần nhập mã danh mục."
            });
        }

        // Sử dụng transaction Serializable để hạn chế
        // xung đột dữ liệu khi có nhiều thao tác đồng thời.
        await using var tx = await db.Database
            .BeginTransactionAsync(
                System.Data.IsolationLevel.Serializable);

        try
        {
            // Chuẩn hóa dữ liệu đầu vào.
            var now = DateTime.UtcNow;
            var name = dto.Name.Trim();
            var code = dto.Code?.Trim();

            // Lưu ID của bản ghi sau khi thêm hoặc cập nhật,
            // phục vụ việc ghi nhật ký hoạt động của Admin.
            int entityId;

            switch (kind)
            {
                // =============================================
                // THÊM HOẶC CẬP NHẬT NHÓM DỊCH VỤ
                // =============================================

                case "categories":

                    // Tạo nhóm dịch vụ mới hoặc tìm bản ghi hiện có.
                    var c = id == 0
                        ? new ServiceCategory
                        {
                            CreatedAt = now
                        }
                        : await db.ServiceCategory.FindAsync(id);

                    if (c == null)
                        return NotFound();

                    // Cập nhật thông tin nhóm dịch vụ.
                    c.CategoryName = name;
                    c.Description = dto.Description;
                    c.IsActive = dto.IsActive;

                    // Chỉ thêm vào DbContext nếu là bản ghi mới.
                    if (id == 0)
                        db.ServiceCategory.Add(c);

                    await db.SaveChangesAsync();

                    entityId = c.ServiceCategoryId;

                    break;

                // =============================================
                // THÊM HOẶC CẬP NHẬT DỊCH VỤ SỬA CHỮA
                // =============================================

                case "services":

                    // Kiểm tra nhóm dịch vụ có tồn tại hay không.
                    // Nếu dịch vụ được kích hoạt thì nhóm dịch vụ
                    // tương ứng cũng phải đang hoạt động.
                    if (!await db.ServiceCategory.AnyAsync(c =>
                            c.ServiceCategoryId == dto.CategoryId &&
                            (!dto.IsActive || c.IsActive)))
                    {
                        return BadRequest(new
                        {
                            message = "Danh mục dịch vụ không hợp lệ."
                        });
                    }

                    // Tạo dịch vụ mới hoặc tìm dịch vụ cần cập nhật.
                    var s = id == 0
                        ? new Service
                        {
                            CreatedAt = now
                        }
                        : await db.Service.FindAsync(id);

                    if (s == null)
                        return NotFound();

                    // Cập nhật thông tin dịch vụ.
                    s.ServiceName = name;
                    s.Description = dto.Description;
                    s.CategoryId = dto.CategoryId!.Value;
                    s.IsActive = dto.IsActive;

                    if (id == 0)
                        db.Service.Add(s);

                    await db.SaveChangesAsync();

                    entityId = s.ServiceId;

                    break;

                // =============================================
                // THÊM HOẶC CẬP NHẬT HẠNG MỤC SỬA CHỮA
                // =============================================

                case "items":

                    // Kiểm tra mã hạng mục không được trùng lặp.
                    // Loại trừ bản ghi hiện tại khi thực hiện cập nhật.
                    if (await db.RepairItem.AnyAsync(x =>
                            x.ItemCode == code &&
                            x.RepairItemId != id))
                    {
                        return Conflict(new
                        {
                            message = "Mã hạng mục đã tồn tại."
                        });
                    }

                    // Tạo hạng mục mới hoặc tìm hạng mục hiện có.
                    var i = id == 0
                        ? new RepairItem
                        {
                            CreatedAt = now
                        }
                        : await db.RepairItem.FindAsync(id);

                    if (i == null)
                        return NotFound();

                    // Cập nhật thông tin hạng mục sửa chữa.
                    i.ItemCode = code!;
                    i.ItemName = name;
                    i.Description = dto.Description;
                    i.Unit = dto.Unit;

                    // Giá mặc định của hạng mục trong danh mục hệ thống.
                    i.DefaultPrice = dto.Price;

                    i.IsActive = dto.IsActive;
                    i.UpdatedAt = now;

                    if (id == 0)
                        db.RepairItem.Add(i);

                    await db.SaveChangesAsync();

                    entityId = i.RepairItemId;

                    break;

                // =============================================
                // THÊM HOẶC CẬP NHẬT LINH KIỆN SỬA CHỮA
                // =============================================

                case "parts":

                    // Kiểm tra mã linh kiện không được trùng lặp.
                    // Loại trừ bản ghi hiện tại khi thực hiện cập nhật.
                    if (await db.RepairPart.AnyAsync(x =>
                            x.PartCode == code &&
                            x.RepairPartId != id))
                    {
                        return Conflict(new
                        {
                            message = "Mã linh kiện đã tồn tại."
                        });
                    }

                    // Tạo linh kiện mới hoặc tìm linh kiện hiện có.
                    var p = id == 0
                        ? new RepairPart
                        {
                            CreatedAt = now
                        }
                        : await db.RepairPart.FindAsync(id);

                    if (p == null)
                        return NotFound();

                    // Cập nhật thông tin linh kiện.
                    p.PartCode = code!;
                    p.PartName = name;
                    p.Description = dto.Description;
                    p.Unit = dto.Unit;

                    // Giá hiện tại của linh kiện trong danh mục hệ thống.
                    p.CurrentPrice = dto.Price;

                    p.IsActive = dto.IsActive;
                    p.UpdatedAt = now;

                    if (id == 0)
                        db.RepairPart.Add(p);

                    await db.SaveChangesAsync();

                    entityId = p.RepairPartId;

                    break;

                default:
                    return NotFound();
            }

            // =================================================
            // GHI NHẬT KÝ HOẠT ĐỘNG CỦA ADMIN
            // =================================================

            // Lưu thông tin người thực hiện, loại danh mục,
            // thao tác và ID bản ghi bị tác động.
            //
            // Ví dụ:
            // - catalog:categories:create
            // - catalog:services:update
            // - catalog:items:create
            // - catalog:parts:update
            db.AdminActionLogs.Add(new AdminActionLog
            {
                ActorUserId = int.Parse(
                    User.FindFirstValue(ClaimTypes.NameIdentifier)!),

                Action = "catalog:" + kind + ":" +
                         (id == 0 ? "create" : "update"),

                EntityId = entityId,
                CreatedAt = now
            });

            // Lưu nhật ký và hoàn tất transaction.
            // Dữ liệu danh mục và nhật ký được lưu
            // trong cùng một transaction.
            await db.SaveChangesAsync();
            await tx.CommitAsync();

            return Ok(new
            {
                id = entityId
            });
        }
        catch (DbUpdateException ex)
        {
            // Ghi log khi xảy ra lỗi cập nhật database,
            // chẳng hạn vi phạm ràng buộc hoặc trùng lặp dữ liệu.
            logger.LogWarning(ex, "Catalog conflict");

            return Conflict(new
            {
                message = "Dữ liệu không hợp lệ hoặc trùng lặp."
            });
        }
    }

    // =========================================================
    // TRA CỨU NHẬT KÝ HOẠT ĐỘNG CỦA ADMIN
    // =========================================================

    // Lấy danh sách nhật ký thao tác của Admin trên hệ thống.
    // Lưu ý: API này lấy toàn bộ AdminActionLogs,
    // không chỉ giới hạn các thao tác quản lý danh mục.
    //
    // Sắp xếp theo ID giảm dần, mỗi trang tối đa 30 bản ghi.
    [HttpGet("audit/logs")]
    public async Task<IActionResult> Audit(int page = 1)
        => Ok(await db.AdminActionLogs
            .AsNoTracking()
            .OrderByDescending(x => x.AdminActionLogId)
            .Skip((Math.Clamp(page, 1, 100000) - 1) * 30)
            .Take(30)
            .ToListAsync());
}