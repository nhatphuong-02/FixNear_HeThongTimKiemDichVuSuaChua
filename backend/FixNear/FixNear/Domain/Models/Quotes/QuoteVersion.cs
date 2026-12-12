namespace FixNear.Domain.Models.Quotes;

public class QuoteVersion
{
    public int Id { get; set; }

    public int QuoteId { get; set; }

    public int VersionNo { get; set; }

    public int? ActorUserId { get; set; }

    public bool CustomerVisible { get; set; }

    public string Reason { get; set; } = "";

    public string SnapshotJson { get; set; } = "";

    public DateTime CreatedAt { get; set; }
}
