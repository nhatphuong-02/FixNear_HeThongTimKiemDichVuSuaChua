namespace FixNear.Domain.Models.Complaints;

public sealed class Complaint
{
    public int Id { get; set; }
    public int RepairRequestId { get; set; }
    public int ShopId { get; set; }
    public int CustomerUserId { get; set; }
    public string Subject { get; set; } = "";
    public string Description { get; set; } = "";
    public int State { get; set; } // 1 Open, 2 Investigating, 3 Resolved, 4 Rejected
    public bool IsOpen { get; set; }
    public DateTime CreatedAt { get; set; }
    public DateTime? ClosedAt { get; set; }
}
