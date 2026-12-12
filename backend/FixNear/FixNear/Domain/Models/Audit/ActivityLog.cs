namespace FixNear.Domain.Models.Audit;

public sealed class ActivityLog
{
    public long Id { get; set; }
    public int? ActorUserId { get; set; }
    public string Method { get; set; } = "";
    public string Operation { get; set; } = "";
    public int StatusCode { get; set; }
    public string TraceId { get; set; } = "";
    public DateTime CreatedAt { get; set; }
}
