using FixNear.Features.Repairs.DTOs;

namespace FixNear.Features.Repairs.Interfaces;

public interface IRepairScheduleService
{
    Task<ScheduleActionResult> RespondAsync(int userId, int repairRequestId,
        int scheduleId, bool accept, string? reason, CancellationToken cancellationToken = default);

    Task<ScheduleActionResult> CancelAsync(int userId, int shopId,
        int scheduleId, string reason, CancellationToken cancellationToken = default);
}
