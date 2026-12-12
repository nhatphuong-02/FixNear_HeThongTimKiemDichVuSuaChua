namespace FixNear.Domain.Enums;

public enum RepairScheduleStatus
{
    Scheduled = 1,    // Đề xuất giữ chỗ hoặc lịch đã xác nhận (xem CustomerConfirmedAt)
    Rescheduled = 2,  // Lịch đã được đổi giờ
    Completed = 3,    // Buổi hẹn đã diễn ra
    Cancelled = 4     // Lịch đã bị hủy
}
