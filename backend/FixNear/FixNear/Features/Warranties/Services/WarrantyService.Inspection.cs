using System.Data;
using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Warranties;
using FixNear.Features.Warranties.DTOs;
using FixNear.Infrastructure.Security;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Warranties.Services;

public sealed partial class WarrantyService
{
    // Kỹ thuật viên ghi kết quả kiểm tra, không có quyền tự từ chối yêu cầu.
    public async Task<WarrantyResult> Inspect(ClaimsPrincipal user, int id, WarrantyInspectionInput dto)
    {
        if (!user.IsInRole("3")) return Forbidden();
        if (!dto.IsCovered.HasValue || string.IsNullOrWhiteSpace(dto.Note) || dto.Note.Trim().Length < 3)
            return BadRequest();
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var r = await LoadRequest(user, id);
        if (r == null) return NotFound();
        if (r.Status != (int)WarrantyRequestStatus.InProgress || r.InspectionCovered.HasValue)
            return Conflict(new { message = "Chỉ ghi kết quả kiểm tra một lần trong giai đoạn đang bảo hành." });
        r.InspectionCovered = dto.IsCovered.Value;
        r.InspectionNote = dto.Note.Trim();
        r.InspectedAt = DateTime.UtcNow;
        AddHistory(r, user.UserId(), $"Kiểm tra: {(dto.IsCovered.Value ? "đủ điều kiện" : "không đủ điều kiện")}. {dto.Note.Trim()}");
        await Access.Notify(db, (await Recipients(r)).Where(x => x != user.UserId()), "Kết quả kiểm tra bảo hành",
            dto.IsCovered.Value ? "Thiết bị đủ điều kiện bảo hành." : "Kỹ thuật viên báo cáo không đủ điều kiện; chờ cửa hàng quyết định.",
            (int)NotificationRefType.WarrantyRequest, id);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return Ok(new { r.WarrantyRequestId, r.Status, r.InspectionCovered, r.InspectionNote, r.InspectedAt });
    }

    // Sau nghiệm thu, khách ghi nhận kết quả hoặc phản ánh không đồng ý.
    // Phản hồi không tự mở lại hồ sơ, không tạo hóa đơn hay gia hạn phiếu.
    public async Task<WarrantyResult> Feedback(ClaimsPrincipal user, int id, WarrantyFeedbackInput dto)
    {
        if (!user.IsInRole("1")) return Forbidden();
        var note = dto.Note?.Trim();
        if (!dto.Accepted.HasValue || (dto.Accepted == false && string.IsNullOrWhiteSpace(note))) return BadRequest();
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var r = await LoadRequest(user, id);
        if (r == null) return NotFound();
        if (r.Status != (int)WarrantyRequestStatus.Resolved || r.CustomerRespondedAt.HasValue)
            return Conflict(new { message = "Chỉ phản hồi một lần sau khi cửa hàng nghiệm thu." });
        r.CustomerAccepted = dto.Accepted.Value;
        r.CustomerFeedback = note;
        r.CustomerRespondedAt = DateTime.UtcNow;
        AddHistory(r, user.UserId(), $"Khách {(dto.Accepted.Value ? "đồng ý" : "không đồng ý")} kết quả: {note}");
        await Access.Notify(db, await Access.ShopUsers(db, r.Warranty.RepairRequest.ShopId), "Phản hồi kết quả bảo hành",
            dto.Accepted.Value ? "Khách hàng đồng ý kết quả." : "Khách hàng chưa đồng ý kết quả; cần liên hệ hỗ trợ.",
            (int)NotificationRefType.WarrantyRequest, id);
        await db.SaveChangesAsync();
        await tx.CommitAsync();
        return Ok(new { r.WarrantyRequestId, r.CustomerAccepted, r.CustomerFeedback, r.CustomerRespondedAt });
    }

    private Task<WarrantyRequest?> LoadRequest(ClaimsPrincipal user, int id) => RequestScope(user)
        .Include(r => r.Warranty).ThenInclude(w => w.RepairRequest)
        .SingleOrDefaultAsync(r => r.WarrantyRequestId == id);

    private Task<int> CustomerUserId(int customerId) => db.CustomerProfile.Where(c => c.CustomerId == customerId)
        .Select(c => c.UserId).SingleAsync();

    private async Task<List<int>> Recipients(WarrantyRequest r)
    {
        var recipients = await Access.ShopUsers(db, r.Warranty.RepairRequest.ShopId);
        recipients.Add(await CustomerUserId(r.CustomerId));
        if (r.TechnicianId.HasValue)
            recipients.AddRange(await db.TechnicianProfile.Where(t => t.TechnicianId == r.TechnicianId).Select(t => t.UserId).ToListAsync());
        return recipients;
    }

    // Sự kiện không đổi trạng thái vẫn được ghi lịch sử, giữ nguyên 7 trạng thái V8.
    private void AddHistory(WarrantyRequest r, int userId, string note)
    {
        r.UpdatedAt = DateTime.UtcNow;
        db.WarrantyHistory.Add(new WarrantyHistory { WarrantyRequestId = r.WarrantyRequestId,
            ChangedByUserId = userId, OldStatus = r.Status, NewStatus = r.Status,
            Note = LimitNote(note), CreatedAt = DateTime.UtcNow });
    }

    private static string LimitNote(string note) => note.Length <= 500 ? note : note[..500];
}
