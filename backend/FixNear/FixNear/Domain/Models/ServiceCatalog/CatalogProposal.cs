namespace FixNear.Domain.Models.ServiceCatalog;

public sealed class CatalogProposal
{
    public int Id { get; set; }
    public int ShopId { get; set; }
    public int SubmittedByUserId { get; set; }
    public int Kind { get; set; } // 1 service, 2 repair item, 3 part
    public int? CategoryId { get; set; }
    public string Name { get; set; } = "";
    public string? Code { get; set; }
    public string? Unit { get; set; }
    public string Description { get; set; } = "";
    public decimal SuggestedPrice { get; set; }
    public int State { get; set; } // 1 pending, 2 needs revision, 3 approved, 4 rejected, 5 cancelled
    public int? CatalogId { get; set; }
    public int? ReviewedByUserId { get; set; }
    public string? ReviewNote { get; set; }
    public DateTime CreatedAt { get; set; }
    public DateTime? ReviewedAt { get; set; }
}
