namespace FixNear.Domain.Models.Complaints;

public sealed class ComplaintEvent
{
    public int Id { get; set; }
    public int ComplaintId { get; set; }
    public int ActorUserId { get; set; }
    public int State { get; set; }
    public string Note { get; set; } = "";
    public DateTime CreatedAt { get; set; }
}
