using FixNear.Features.Fees.DTOs;
using FixNear.Infrastructure.Security;
using FixNear.Domain.Models.Billing;
using System.ComponentModel.DataAnnotations;
using System.Data;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Fees.Controllers;

[ApiController]
[Authorize]
[Route("api/fees")]
public sealed class FeesController(FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // CÁC HÀM HỖ TRỢ
    // =========================================================

    // Kiểm tra số tiền hợp lệ:
    // - Không được âm.
    // - Không vượt quá 10.000.000 VNĐ.
    // - Không chứa phần thập phân.
    private static bool Valid(decimal x)
        => x >= 0 &&
           x <= 10000000 &&
           x == decimal.Truncate(x);

    // Lấy mức phí nền tảng hiện tại của hệ thống.
    // Nếu chưa có cấu hình thì mặc định bằng 0.
    private async Task<decimal> Platform()
        => await db.PlatformFeeSettings
            .Where(x => x.Id == 1)
            .Select(x => (decimal?)x.Amount)
            .SingleOrDefaultAsync() ?? 0m;

    // =========================================================
    // XEM TRƯỚC CHI PHÍ DỊCH VỤ
    // =========================================================

    // Cho phép người dùng xem trước phí di chuyển và phí nền tảng.
    // API công khai, không yêu cầu đăng nhập.
    [HttpGet("preview")]
    [AllowAnonymous]
    public async Task<IActionResult> Preview(
        int shopId,
        int repairMethod)
    {
        // Kiểm tra hình thức sửa chữa hợp lệ.
        // 1: Sửa chữa tại nhà.
        // 2: Sửa chữa tại cửa hàng.
        if (repairMethod is not (1 or 2))
        {
            return BadRequest(new
            {
                message = "Hình thức sửa không hợp lệ."
            });
        }

        // Chỉ lấy thông tin phí của cửa hàng đã được xác minh
        // và đang hoạt động.
        var shop = await db.Shop
            .AsNoTracking()
            .Where(s =>
                s.ShopId == shopId &&
                s.IsVerified &&
                s.Status == 1)
            .Select(s => new
            {
                s.TravelFee
            })
            .SingleOrDefaultAsync();

        if (shop == null)
            return NotFound();

        // Chỉ áp dụng phí di chuyển khi khách hàng chọn sửa tại nhà.
        // Sửa chữa tại cửa hàng không phát sinh phí di chuyển.
        var travelFee = repairMethod == 1
            ? shop.TravelFee
            : 0m;

        var platformFee = await Platform();

        return Ok(new
        {
            shopId,
            repairMethod,
            travelFee,
            platformFee,

            // Tổng phí phụ thu, chưa bao gồm chi phí sửa chữa.
            totalFees = travelFee + platformFee,

            currency = "VND"
        });
    }

    // =========================================================
    // QUẢN LÝ PHÍ DI CHUYỂN CỦA CỬA HÀNG
    // =========================================================

    // Lấy mức phí di chuyển hiện tại của cửa hàng.
    // Admin được phép xem tất cả cửa hàng.
    // Đối tác hoặc quản lý chỉ được xem cửa hàng thuộc phạm vi quyền.
    [HttpGet("shops/{shopId:int}")]
    [Authorize(Roles = "2,4")]
    public async Task<IActionResult> ShopFee(int shopId)
    {
        // Kiểm tra quyền truy cập cửa hàng nếu không phải Admin.
        if (!User.IsInRole("4") &&
            !await Access.Shops(db, User.UserId())
                .AnyAsync(s => s.ShopId == shopId))
        {
            return NotFound();
        }

        var shop = await db.Shop
            .Where(s => s.ShopId == shopId)
            .Select(s => new
            {
                s.ShopId,
                s.TravelFee
            })
            .SingleOrDefaultAsync();

        return shop == null
            ? NotFound()
            : Ok(shop);
    }

    // Cập nhật mức phí di chuyển của cửa hàng.
    [HttpPut("shops/{shopId:int}")]
    [Authorize(Roles = "2")]
    public async Task<IActionResult> SetTravel(
        int shopId,
        FeeInput dto)
    {
        // Kiểm tra số tiền hợp lệ trước khi cập nhật.
        if (!Valid(dto.Amount))
            return BadRequest();

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra người dùng có quyền thực hiện nghiệp vụ
        // tại cửa hàng tương ứng hay không.
        if (!await Access.CanOperate(db, User.UserId(), shopId))
            return NotFound();

        var s = await db.Shop
            .SingleAsync(s => s.ShopId == shopId);

        // Cập nhật phí di chuyển do cửa hàng thiết lập.
        s.TravelFee = dto.Amount;

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new
        {
            s.ShopId,
            s.TravelFee
        });
    }

    // =========================================================
    // QUẢN LÝ PHÍ NỀN TẢNG
    // =========================================================

    // Admin xem mức phí nền tảng hiện tại của hệ thống.
    [HttpGet("platform")]
    [Authorize(Roles = "4")]
    public async Task<IActionResult> GetPlatform()
        => Ok(new
        {
            amount = await Platform(),
            currency = "VND"
        });

    // Admin cập nhật mức phí sử dụng nền tảng FixNear.
    [HttpPut("platform")]
    [Authorize(Roles = "4")]
    public async Task<IActionResult> SetPlatform(FeeInput dto)
    {
        if (!Valid(dto.Amount))
            return BadRequest();

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Hệ thống sử dụng một bản ghi cấu hình phí nền tảng
        // cố định với Id = 1.
        var setting = await db.PlatformFeeSettings
            .SingleOrDefaultAsync(x => x.Id == 1);

        // Nếu chưa có cấu hình thì tạo bản ghi mới.
        if (setting == null)
        {
            setting = new PlatformFeeSetting
            {
                Id = 1
            };

            db.PlatformFeeSettings.Add(setting);
        }

        // Cập nhật mức phí và thông tin người thực hiện thay đổi.
        setting.Amount = dto.Amount;
        setting.UpdatedAt = DateTime.UtcNow;
        setting.UpdatedByUserId = User.UserId();

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(new
        {
            setting.Amount
        });
    }

    // =========================================================
    // QUẢN LÝ ĐỐI SOÁT PHÍ NỀN TẢNG
    // =========================================================

    // Lấy danh sách hóa đơn phát sinh phí nền tảng.
    // Hỗ trợ phân trang, lọc theo cửa hàng và trạng thái đối soát.
    [HttpGet("settlements")]
    [Authorize(Roles = "2,4")]
    public async Task<IActionResult> Settlements(
        int? shopId = null,
        bool? settled = null,
        int page = 1,
        int pageSize = 20)
    {
        // Chuẩn hóa tham số phân trang.
        (page, pageSize) = Access.Page(page, pageSize);

        // Chỉ lấy các hóa đơn đủ điều kiện đối soát:
        // - Hóa đơn đã thanh toán.
        // - Có thời điểm thanh toán.
        // - Có phát sinh phí nền tảng.
        // - Có giao dịch thanh toán thành công.
        var q = db.Invoice
            .AsNoTracking()
            .Where(i =>
                i.Status == 2 &&
                i.PaidAt != null &&
                i.PlatformFee > 0 &&
                db.Payment.Any(p =>
                    p.InvoiceId == i.InvoiceId &&
                    p.Status == 2));

        // Admin được xem toàn bộ hóa đơn cần đối soát.
        // Đối tác hoặc quản lý chỉ được xem hóa đơn của cửa hàng
        // thuộc phạm vi quyền và được phát hành kể từ khi tham gia.
        if (!User.IsInRole("4"))
        {
            var shops = Access.Shops(db, User.UserId());

            q = q.Where(i =>
                shops.Any(s =>
                    s.ShopId == i.ShopId &&
                    i.IssuedAt >= s.JoinedAt));
        }

        // Lọc theo cửa hàng.
        if (shopId.HasValue)
            q = q.Where(i => i.ShopId == shopId);

        // Lọc theo trạng thái đối soát:
        // true: Đã đối soát.
        // false: Chưa đối soát.
        // null: Lấy tất cả.
        if (settled.HasValue)
        {
            q = q.Where(i =>
                db.PlatformFeeSettlements.Any(s =>
                    s.InvoiceId == i.InvoiceId) == settled.Value);
        }

        // Lấy danh sách hóa đơn và thông tin đối soát tương ứng.
        var items = await q
            .OrderByDescending(i => i.InvoiceId)
            .Skip((page - 1) * pageSize)
            .Take(pageSize)
            .Select(i => new
            {
                i.InvoiceId,
                i.InvoiceNumber,
                i.ShopId,
                i.PlatformFee,
                i.PaidAt,

                // Nếu chưa được đối soát thì settlement có giá trị null.
                settlement = db.PlatformFeeSettlements
                    .Where(s => s.InvoiceId == i.InvoiceId)
                    .Select(s => new
                    {
                        s.Amount,
                        s.Reference,
                        s.ConfirmedAt
                    })
                    .FirstOrDefault()
            })
            .ToListAsync();

        return Ok(new
        {
            page,
            pageSize,

            // Tổng số hóa đơn thỏa mãn điều kiện lọc.
            total = await q.CountAsync(),

            // Tổng phí nền tảng của toàn bộ hóa đơn thỏa mãn bộ lọc,
            // không giới hạn trong trang hiện tại.
            amount = await q.SumAsync(i => i.PlatformFee),

            items
        });
    }

    // =========================================================
    // XÁC NHẬN ĐỐI SOÁT PHÍ NỀN TẢNG
    // =========================================================

    // Admin xác nhận đã đối soát phí nền tảng của một hóa đơn.
    [HttpPost("settlements/{invoiceId:int}/confirm")]
    [Authorize(Roles = "4")]
    public async Task<IActionResult> Confirm(
        int invoiceId,
        SettlementInput dto)
    {
        // Chuẩn hóa mã tham chiếu đối soát.
        var reference = dto.Reference?.Trim();

        // Mã tham chiếu không được để trống
        // và phải có ít nhất 5 ký tự.
        if (string.IsNullOrEmpty(reference) ||
            reference.Length < 5)
        {
            return BadRequest();
        }

        // Sử dụng transaction Serializable để hạn chế
        // việc xác nhận đối soát trùng lặp khi xử lý đồng thời.
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        // Kiểm tra hóa đơn có đủ điều kiện đối soát hay không.
        var i = await db.Invoice
            .SingleOrDefaultAsync(i =>
                i.InvoiceId == invoiceId &&
                i.Status == 2 &&
                i.PaidAt != null &&
                i.PlatformFee > 0 &&
                db.Payment.Any(p =>
                    p.InvoiceId == i.InvoiceId &&
                    p.Status == 2));

        if (i == null)
            return NotFound();

        // Không cho phép đối soát nhiều lần trên cùng một hóa đơn.
        // Mã tham chiếu đối soát cũng không được sử dụng lại.
        if (await db.PlatformFeeSettlements.AnyAsync(s =>
                s.InvoiceId == invoiceId ||
                s.Reference == reference))
        {
            return Conflict(new
            {
                message = "Hóa đơn hoặc mã đối soát đã dùng."
            });
        }

        // Tạo bản ghi xác nhận đối soát.
        // Số tiền lấy từ phí nền tảng đã lưu trên hóa đơn,
        // không sử dụng mức phí cấu hình hiện tại.
        var s = new PlatformFeeSettlement
        {
            InvoiceId = i.InvoiceId,
            Amount = i.PlatformFee,
            Reference = reference,
            ConfirmedByUserId = User.UserId(),
            ConfirmedAt = DateTime.UtcNow
        };

        db.PlatformFeeSettlements.Add(s);

        await db.SaveChangesAsync();
        await tx.CommitAsync();

        return Ok(s);
    }
}