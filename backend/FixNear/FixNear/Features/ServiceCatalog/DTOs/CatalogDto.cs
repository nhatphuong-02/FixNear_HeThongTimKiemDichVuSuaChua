using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.ServiceCatalog.DTOs;

public sealed class CatalogDto
{
    [Required, MaxLength(200)]
    public string Name { get; set; } = "";
    [MaxLength(50)]
    public string? Code { get; set; }
    [MaxLength(500)]
    public string? Description { get; set; }
    [MaxLength(50)]
    public string? Unit { get; set; }
    [Range(0, 9999999999999d)]
    public decimal Price { get; set; }

    public int? CategoryId { get; set; }

    public bool IsActive { get; set; } = true;
}
