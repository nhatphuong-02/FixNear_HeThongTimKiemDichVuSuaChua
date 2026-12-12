namespace FixNear.Domain.Models.Notifications;

public sealed class PushDelivery
{
    public long Id { get; set; }
    public int UserNotificationId { get; set; }
    public int DeviceId { get; set; }
    public int UserId { get; set; }
    public int Attempts { get; set; }
    public int State { get; set; } // 0 pending, 1 sent, 2 dead, 3 leased
    public DateTime NextAttemptAt { get; set; }
    public Guid? LeaseId { get; set; }
}
