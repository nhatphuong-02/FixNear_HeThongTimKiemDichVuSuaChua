namespace FixNear.Domain.Models.Identity;

public sealed class RefreshSession
{
    public int Id { get; set; }
    public int UserId { get; set; }
    public Guid FamilyId { get; set; }
    public string TokenHash { get; set; } = "";
    public string PasswordFingerprint { get; set; } = "";
    public int RoleType { get; set; }
    public DateTime CreatedAt { get; set; }
    public DateTime ExpiresAt { get; set; }
    public DateTime? RevokedAt { get; set; }
}
