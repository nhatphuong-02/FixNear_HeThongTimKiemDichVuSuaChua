namespace FixNear.Domain.Models.Notifications;

public sealed class PushDevice
{
    public int Id { get; set; }
    public int UserId { get; set; }
    public string Token { get; set; } = "";
    public string TokenHash { get; set; } = "";
    public string Platform { get; set; } = "";
    public bool IsActive { get; set; }
    public DateTime LastSeenAt { get; set; }
}
