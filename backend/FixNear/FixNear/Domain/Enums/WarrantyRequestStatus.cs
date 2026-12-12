namespace FixNear.Domain.Enums;

// Giữ giá trị tương thích DB V8–V12.
public enum WarrantyRequestStatus
{
    Open = 1,
    Assigned = 2,
    InProgress = 3,
    TechnicianCompleted = 4,
    Resolved = 5,
    Rejected = 6,
    Cancelled = 7
}
