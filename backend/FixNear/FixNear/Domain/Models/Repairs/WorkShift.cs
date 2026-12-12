namespace FixNear.Domain.Models.Repairs;

public sealed class WorkShift
{
    public int Id { get; set; }
    public int ShopId { get; set; }
    public int TechnicianId { get; set; }
    public int CreatedByUserId { get; set; }
    public DateTime StartUtc { get; set; }
    public DateTime EndUtc { get; set; }
    public bool IsCancelled { get; set; }
    public DateTime CreatedAt { get; set; }
}
