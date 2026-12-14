using System.Data;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Notifications;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Notifications.Services;

/// <summary>Cảnh báo một lần cho mỗi lịch hiện tại; không tự đổi lịch hoặc xác nhận thay khách.</summary>
public sealed class OverdueScheduleWorker(
    IServiceScopeFactory scopes,
    ILogger<OverdueScheduleWorker> log,
    IHostApplicationLifetime lifetime) : BackgroundService
{
    public const string AlertTitle = "Lịch hẹn đã quá hạn — cần xử lý";

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        // Chỉ dùng DI/DB sau khi host đã bind cổng thành công. Khi startup thất bại,
        // worker còn chờ ở đây và được hủy, không truy cập provider đang dispose.
        using var stop = CancellationTokenSource.CreateLinkedTokenSource(
            stoppingToken, lifetime.ApplicationStopping);
        var ready = new TaskCompletionSource(TaskCreationOptions.RunContinuationsAsynchronously);
        using var started = lifetime.ApplicationStarted.Register(() => ready.TrySetResult());
        try
        {
            await ready.Task.WaitAsync(stop.Token);
            using var timer = new PeriodicTimer(TimeSpan.FromMinutes(1));
            do
            {
                stop.Token.ThrowIfCancellationRequested();
                try
                {
                    using var scope = scopes.CreateScope();
                    await NotifyAsync(scope.ServiceProvider.GetRequiredService<FixNearDbContext>(), DateTime.UtcNow, stop.Token);
                }
                catch (OperationCanceledException) when (stop.IsCancellationRequested) { break; }
                catch (Exception) when (stop.IsCancellationRequested) { break; }
                catch (Exception error) { log.LogError(error, "Không thể kiểm tra lịch hẹn quá hạn."); }
            } while (await timer.WaitForNextTickAsync(stop.Token));
        }
        catch (OperationCanceledException) when (stop.IsCancellationRequested)
        {
            // Host dừng hoặc startup thất bại: kết thúc worker bình thường.
        }
    }

    public static async Task<int> NotifyAsync(FixNearDbContext db, DateTime now, CancellationToken stop = default)
    {
        // Serializable bảo vệ kiểm tra/tạo khi có nhiều instance; lịch đổi mới có ID riêng.
        await using var transaction = db.Database.CurrentTransaction == null
            ? await db.Database.BeginTransactionAsync(IsolationLevel.Serializable, stop) : null;
        var schedules = await db.RepairSchedule.AsNoTracking()
            .Where(s => s.IsCurrent && s.Status == (int)RepairScheduleStatus.Scheduled && s.EndTime < now &&
                s.RepairRequest.Status == (int)RepairRequestStatus.Assigned &&
                !db.Notification.Any(n => n.RefType == (int)NotificationRefType.RepairSchedule && n.RefId == s.RepairScheduleId && n.Title == AlertTitle))
            .OrderBy(s => s.EndTime).Take(100)
            .Select(s => new { s.RepairScheduleId, s.RepairRequest.ShopId, s.EndTime }).ToListAsync(stop);
        var count = 0;
        foreach (var schedule in schedules)
        {
            var users = await db.ShopMember.AsNoTracking().Where(m => m.ShopId == schedule.ShopId &&
                m.Status == ShopMemberStatus.Active && m.LeftAt == null && m.Manager.User.Status == 1 &&
                (m.ShopRole == ShopRole.Owner || m.ShopRole == ShopRole.Manager))
                .Select(m => m.Manager.UserId).Distinct().ToListAsync(stop);
            if (users.Count == 0) continue;
            var notification = new Notification
            {
                Title = AlertTitle,
                Body = "Lịch khảo sát đã hết thời gian hẹn nhưng chưa hoàn tất. Mở yêu cầu để liên hệ khách hàng và đề xuất lịch mới.",
                RefType = (int)NotificationRefType.RepairSchedule, RefId = schedule.RepairScheduleId, CreatedAt = now
            };
            foreach (var user in users) notification.UserNotification.Add(new UserNotification { UserId = user, CreatedAt = now, IsRead = false });
            db.Notification.Add(notification);
            count++;
        }
        await db.SaveChangesAsync(stop);
        if (transaction != null) await transaction.CommitAsync(stop);
        return count;
    }
}
