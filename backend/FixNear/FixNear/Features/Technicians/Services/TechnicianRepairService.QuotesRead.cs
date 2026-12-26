using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Technicians.Services;

public sealed partial class TechnicianRepairService
{
    /// <summary>Chỉ đọc báo giá thuộc kỹ thuật viên đã nhận phân công hiện tại.</summary>
    public async Task<object> GetQuotesAsync(int userId, int repairRequestId)
    {
        var assignment = await GetAcceptedAssignmentAsync(userId, repairRequestId);
        var data = await _db.Quote.AsNoTracking()
            .Where(q => q.RepairRequestId == repairRequestId && q.TechnicianId == assignment.TechnicianId)
            .OrderByDescending(q => q.CreatedAt).ThenByDescending(q => q.QuoteId)
            .Select(q => new
            {
                q.QuoteId, q.RepairRequestId, q.QuoteNumber, q.Status,
                q.CustomerResponse, q.IsSupplemental, q.TotalAmount,
                TravelFee = q.IsSupplemental ? 0m : q.RepairRequest.TravelFee,
                PlatformFee = q.IsSupplemental ? 0m : q.RepairRequest.PlatformFee
            }).ToListAsync();
        return new
        {
            message = "Lấy danh sách báo giá thành công.", data,
            travelFee = assignment.RepairRequest.TravelFee,
            platformFee = assignment.RepairRequest.PlatformFee
        };
    }
}
