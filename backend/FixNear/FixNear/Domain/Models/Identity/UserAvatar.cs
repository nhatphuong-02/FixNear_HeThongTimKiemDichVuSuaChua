using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Identity;

[Table("UserAvatar")]
public sealed class UserAvatar
{
    [Key, DatabaseGenerated(DatabaseGeneratedOption.None)] public int UserId { get; set; }
    public Guid Token { get; set; }
    [MaxLength(20)] public string ContentType { get; set; } = "";
    public byte[] Content { get; set; } = [];
    public DateTime UpdatedAt { get; set; }
}
