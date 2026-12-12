using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.ServiceCatalog.DTOs;

public class ProposalReview
{
    public int State { get; set; }

    [Required,StringLength(1000)]
    public string Note { get; set; } = null!;

    public int? ExistingCatalogId { get; set; } = null;
}
