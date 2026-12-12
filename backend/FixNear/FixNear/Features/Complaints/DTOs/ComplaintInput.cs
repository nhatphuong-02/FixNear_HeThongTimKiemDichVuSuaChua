using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Complaints.DTOs;

public class ComplaintInput
{
    public int RepairRequestId { get; set; }

    [Required,StringLength(200)]
    public string Subject { get; set; } = null!;

    [Required,StringLength(2000)]
    public string Description { get; set; } = null!;
}
