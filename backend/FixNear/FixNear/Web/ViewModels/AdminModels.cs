using System.ComponentModel.DataAnnotations;
namespace FixNear.Web.ViewModels;
public sealed class AdminRow { public string Title { get; init; } = ""; public string Detail { get; init; } = ""; public string Status { get; init; } = ""; public decimal? Amount { get; init; } public DateTime? Created { get; init; } public int Id { get; init; } }
public sealed record AdminOverview(IReadOnlyDictionary<string,int> Counts, string Section, IReadOnlyList<AdminRow> Rows, int Page, int TotalPages, string? Keyword);
public sealed class CatalogEditModel
{
    public int Id { get; set; }
    [Required, RegularExpression("^(category|service)$")] 
    public string Kind { get; set; } = "category";

    [Required, StringLength(200)] 
    public string Name { get; set; } = "";

    [StringLength(1000)]
    public string? Description { get; set; }

    public bool IsActive { get; set; } = true;

    public int? CategoryId { get; set; }

    public IReadOnlyList<AdminRow> Categories { get; set; } = Array.Empty<AdminRow>();
}
