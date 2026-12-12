namespace FixNear.Domain.Models.ServiceCatalog;

public sealed class CatalogProposalEvent
{
    public int Id { get; set; }
    public int ProposalId { get; set; }
    public int ActorUserId { get; set; }
    public int State { get; set; }
    public string Note { get; set; } = "";
    public DateTime CreatedAt { get; set; }
}
