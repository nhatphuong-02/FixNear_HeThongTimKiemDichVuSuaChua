namespace FixNear.Features.Repairs.DTOs;

public class CreateRepairItemResult
{
    public bool Success { get; set; }

    public string Message { get; set; } = string.Empty;

    public int? RepairItemId { get; set; }
}
