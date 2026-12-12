using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Partners;

[Table("AdminActionLog")]
public sealed class AdminActionLog
{
    public int AdminActionLogId { get; set; }
    public int ActorUserId { get; set; }
    [MaxLength(50)] public string Action { get; set; } = "";
    public int EntityId { get; set; }
    [MaxLength(2000)] public string? Note { get; set; }
    public DateTime CreatedAt { get; set; }
}
