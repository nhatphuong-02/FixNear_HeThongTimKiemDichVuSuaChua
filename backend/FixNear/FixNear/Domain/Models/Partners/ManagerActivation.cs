using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Partners;

[Table("ManagerActivation")]
public sealed class ManagerActivation
{
    [Key] public int UserId { get; set; }
    public int ShopId { get; set; }
    [MaxLength(512)] public string CodeHash { get; set; } = "";
    public int FailedAttempts { get; set; }
    public DateTime ExpiresAt { get; set; }
    public DateTime SentAt { get; set; }
    public DateTime? UsedAt { get; set; }
}
