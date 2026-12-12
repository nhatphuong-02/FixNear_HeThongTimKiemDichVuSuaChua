using FixNear.Domain.Enums;
using FixNear.Domain.Models.Warranties;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Warranties.Services;

public static class WarrantyIssuance
{
    // Lưu chính sách bảo hành tại thời điểm gửi báo giá.
    // Được gọi bên trong transaction gửi báo giá.
    // Chi tiết báo giá sau khi gửi không thể chỉnh sửa qua các API hiện tại.
    public static async Task SnapshotTerms(
        FixNearDbContext db,
        int quoteId,
        int shopId)
    {
        // Lấy danh sách chi tiết báo giá.
        var lines = await db.QuoteDetail
            .Where(d => d.QuoteId == quoteId)
            .ToListAsync();

        // Lấy chính sách bảo hành của các dịch vụ thuộc cửa hàng.
        var services = await db.ShopService
            .Where(s => s.ShopId == shopId)
            .Select(s => new
            {
                Id = s.ServiceId,
                s.WarrantyDays,
                s.WarrantyTerms
            })
            .ToDictionaryAsync(s => s.Id);

        // Lấy chính sách bảo hành của các hạng mục sửa chữa.
        var items = await db.ShopRepairItem
            .Where(s => s.ShopId == shopId)
            .Select(s => new
            {
                Id = s.RepairItemId,
                s.WarrantyDays,
                s.WarrantyTerms
            })
            .ToDictionaryAsync(s => s.Id);

        // Lấy chính sách bảo hành của các linh kiện.
        var parts = await db.ShopRepairPart
            .Where(s => s.ShopId == shopId)
            .Select(s => new
            {
                Id = s.RepairPartId,
                s.WarrantyDays,
                s.WarrantyTerms
            })
            .ToDictionaryAsync(s => s.Id);

        foreach (var d in lines)
        {
            // Xác định chính sách bảo hành theo loại chi tiết báo giá.
            // 1: Dịch vụ.
            // 2: Hạng mục sửa chữa.
            // 3: Linh kiện.
            var policy = d.ItemType switch
            {
                1 => services.GetValueOrDefault(d.ServiceRefId ?? 0),
                2 => items.GetValueOrDefault(d.RepairItemRefId ?? 0),
                3 => parts.GetValueOrDefault(d.RepairPartRefId ?? 0),
                _ => null
            };

            // Lưu chính sách bảo hành vào chi tiết báo giá.
            // Nếu không có chính sách, thời hạn bảo hành mặc định là 0 ngày.
            d.WarrantyDays = policy?.WarrantyDays ?? 0;
            d.WarrantyTerms = policy?.WarrantyTerms;
        }
    }

    // Phát hành phiếu bảo hành sau khi xác nhận thanh toán.
    // Được gọi bên trong transaction xác nhận thanh toán.
    // Không áp dụng hồi tố chính sách bảo hành cho các báo giá V7.
    public static async Task<int> Issue(
        FixNearDbContext db,
        int invoiceId,
        int repairId,
        DateTime paidAt)
    {
        // Lấy các chi tiết báo giá đã được chấp nhận
        // và có thời hạn bảo hành lớn hơn 0 ngày.
        var lines = await db.QuoteDetail
            .Where(d =>
                d.Quote.RepairRequestId == repairId &&
                d.Quote.Status == (int)QuoteStatus.Accepted &&
                d.Quote.CustomerResponse == (int)QuoteCustomerResponse.Accepted &&
                d.WarrantyDays > 0)
            .ToListAsync();

        // Lấy danh sách chi tiết báo giá đã được cấp phiếu bảo hành
        // để tránh phát hành trùng lặp cho cùng một hóa đơn.
        var existing = await db.Warranty
            .Where(w =>
                w.InvoiceId == invoiceId &&
                w.QuoteDetailId != null)
            .Select(w => w.QuoteDetailId)
            .ToListAsync();

        // Xác định ngày bắt đầu bảo hành theo múi giờ Việt Nam (UTC+7).
        var start = DateOnly.FromDateTime(paidAt.AddHours(7));

        // Đếm số lượng phiếu bảo hành được phát hành mới.
        int count = 0;

        foreach (var d in lines.Where(d => !existing.Contains(d.QuoteDetailId)))
        {
            // Tạo phiếu bảo hành cho từng chi tiết báo giá đủ điều kiện.
            db.Warranty.Add(new Warranty
            {
                RepairRequestId = repairId,
                InvoiceId = invoiceId,
                QuoteDetailId = d.QuoteDetailId,
                WarrantyCode = $"WT-{Guid.NewGuid():N}",
                StartDate = start,

                // Ngày bắt đầu được tính là ngày bảo hành đầu tiên.
                EndDate = start.AddDays(d.WarrantyDays - 1),

                Terms = d.WarrantyTerms,

                // Trạng thái 1: Phiếu bảo hành có hiệu lực.
                Status = 1,

                CreatedAt = paidAt
            });

            count++;
        }

        // Trả về số lượng phiếu bảo hành được tạo mới.
        // Việc lưu dữ liệu và commit transaction do bên gọi thực hiện.
        return count;
    }
}