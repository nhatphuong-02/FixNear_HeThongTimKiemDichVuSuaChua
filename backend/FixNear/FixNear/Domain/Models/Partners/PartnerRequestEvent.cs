using FixNear.Domain.Enums;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Partners;

[Table("PartnerRequestEvent")]
public sealed class PartnerRequestEvent
{
    public int PartnerRequestEventId { get; set; }
    public int PartnerRequestId { get; set; }
    public int ActorUserId { get; set; }
    public RequestState State { get; set; }
    [MaxLength(2000)] public string? Note { get; set; }
    public DateTime CreatedAt { get; set; }
}
