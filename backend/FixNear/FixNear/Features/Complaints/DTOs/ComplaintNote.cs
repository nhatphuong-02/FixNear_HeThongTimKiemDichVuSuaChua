using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Complaints.DTOs;

public class ComplaintNote
{
    [Required,StringLength(2000)]
    public string Note { get; set; } = null!;

    public int? State { get; set; } = null;
}
