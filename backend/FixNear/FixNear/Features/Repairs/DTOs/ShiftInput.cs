namespace FixNear.Features.Repairs.DTOs;

public class ShiftInput
{
    public int TechnicianId { get; set; }

    public DateTimeOffset Start { get; set; }

    public DateTimeOffset End { get; set; }
}
