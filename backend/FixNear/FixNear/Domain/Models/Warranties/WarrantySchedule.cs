namespace FixNear.Domain.Models.Warranties;

// Một bản ghi cho cả khách hàng và kỹ thuật viên. Không xóa lịch cũ khi đổi hẹn.
public sealed class WarrantySchedule
{
    public int WarrantyScheduleId { get; set; }
    public int WarrantyRequestId { get; set; }
    public int TechnicianId { get; set; }
    public DateTime StartTime { get; set; }
    public DateTime EndTime { get; set; }
    public DateTime CreatedAt { get; set; }
    public int CreatedByUserId { get; set; }
    public DateTime? CustomerConfirmedAt { get; set; }
    public DateTime? CancelledAt { get; set; }
    public string? CancelReason { get; set; }
    public DateTime? CompletedAt { get; set; }
    public bool IsCurrent { get; set; }
    public WarrantyRequest WarrantyRequest { get; set; } = null!;
}
