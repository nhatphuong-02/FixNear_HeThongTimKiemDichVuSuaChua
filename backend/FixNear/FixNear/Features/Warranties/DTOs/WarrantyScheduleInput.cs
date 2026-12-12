using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Warranties.DTOs;

public sealed class WarrantyScheduleInput
{
    public DateTimeOffset StartTime { get; set; }

    public DateTimeOffset EndTime { get; set; }
}
