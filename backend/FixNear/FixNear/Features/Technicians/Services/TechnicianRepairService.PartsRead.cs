using FixNear.Domain.Enums;
using FixNear.Features.Technicians.DTOs;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Technicians.Services;

public sealed partial class TechnicianRepairService
{
    /// <summary>
    /// Snapshot chỉ đọc. Khi ghi nhận, RecordPartUsageAsync vẫn khóa giao dịch và kiểm tra lại
    /// giá/số lượng; dữ liệu hiển thị không phải quyền bỏ qua các điều kiện nghiệp vụ.
    /// </summary>
    public async Task<TechnicianPartsSnapshot> GetPartUsagesAsync(int userId, int repairRequestId)
    {
        var assignment = await GetAcceptedAssignmentAsync(userId, repairRequestId);
        var usages = await _db.RepairPartUsage.AsNoTracking()
            .Where(u => u.RepairRequestId == repairRequestId)
            .OrderByDescending(u => u.CreatedAt).ThenByDescending(u => u.RepairPartUsageId)
            .Select(u => new TechnicianUsedPart(
                u.RepairPartUsageId, u.RepairRequestId, u.RepairPartId,
                u.RepairPart.PartName, u.RepairPart.PartCode, u.RepairPart.Unit,
                u.Quantity, u.UnitPriceAtUsage, u.Amount, u.Note, u.CreatedAt))
            .ToListAsync();

        // Chỉ báo giá đã được khách chấp nhận; cộng cả báo giá gốc và phát sinh.
        var lines = await _db.QuoteDetail.AsNoTracking()
            .Where(d => d.Quote.RepairRequestId == repairRequestId &&
                d.Quote.Status == (int)QuoteStatus.Accepted &&
                d.Quote.CustomerResponse == (int)QuoteCustomerResponse.Accepted &&
                d.ItemType == (int)QuoteItemType.RepairPart && d.RepairPartRefId.HasValue)
            .Select(d => new { PartId = d.RepairPartRefId!.Value, d.Quantity, d.UnitPrice })
            .ToListAsync();
        var ids = lines.Select(l => l.PartId).Distinct().ToArray();
        var parts = await _db.RepairPart.AsNoTracking().Where(p => ids.Contains(p.RepairPartId))
            .Select(p => new { p.RepairPartId, p.PartName, p.PartCode, p.Unit, p.IsActive })
            .ToDictionaryAsync(p => p.RepairPartId);
        var used = usages.GroupBy(u => u.RepairPartId).ToDictionary(g => g.Key, g => g.Sum(u => u.Quantity));
        var approved = lines.GroupBy(l => l.PartId).Where(g => parts.ContainsKey(g.Key)).Select(g =>
        {
            var part = parts[g.Key];
            var quantity = g.Sum(l => l.Quantity);
            var consumed = used.GetValueOrDefault(g.Key);
            var remaining = Math.Max(0m, quantity - consumed);
            var prices = g.Select(l => l.UnitPrice).Distinct().ToArray();
            var conflict = prices.Length != 1 || prices[0] < 0m;
            return new TechnicianApprovedPart(part.RepairPartId, part.PartName, part.PartCode,
                part.Unit, part.IsActive, quantity, consumed, remaining,
                conflict ? null : prices[0], conflict,
                assignment.RepairRequest.Status == (int)RepairRequestStatus.Repairing &&
                part.IsActive && !conflict && remaining > 0m);
        }).OrderBy(p => p.PartName).ToList();

        return new("Lấy linh kiện sử dụng thành công.", usages, approved, usages.Sum(u => u.Amount));
    }
}
