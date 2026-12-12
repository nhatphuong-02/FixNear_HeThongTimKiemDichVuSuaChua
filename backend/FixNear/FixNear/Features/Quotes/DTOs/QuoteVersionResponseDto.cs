using System.Text.Json;

namespace FixNear.Features.Quotes.DTOs;

public class QuoteVersionResponseDto
{
    public int VersionNo { get; set; }

    public DateTime CreatedAt { get; set; }

    public string? Reason { get; set; }

    public int? ActorUserId { get; set; }

    public JsonElement Snapshot { get; set; }
}
