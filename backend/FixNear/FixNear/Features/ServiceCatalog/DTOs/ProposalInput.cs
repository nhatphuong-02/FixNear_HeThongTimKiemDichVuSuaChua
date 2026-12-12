using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.ServiceCatalog.DTOs;

public class ProposalInput
{
    public int Kind { get; set; }

    public int? CategoryId { get; set; }

    [Required,StringLength(200)]
    public string Name { get; set; } = null!;

    [StringLength(50)]
    public string? Code { get; set; }

    [StringLength(50)]
    public string? Unit { get; set; }

    [Required,StringLength(1000)]
    public string Description { get; set; } = null!;

    public decimal SuggestedPrice { get; set; }
}
