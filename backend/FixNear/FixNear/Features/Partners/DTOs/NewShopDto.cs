using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Partners.DTOs;

public sealed class NewShopDto
{
    [Required, MaxLength(200)]
    public string ShopName { get; set; } = "";

    [MaxLength(2000)]
    public string? Description { get; set; }

    [Required, MaxLength(20)]
    public string Phone { get; set; } = "";

    [EmailAddress, MaxLength(200)]
    public string? Email { get; set; }

    [MaxLength(50)]
    public string? TaxCode { get; set; }

    [Range(1,int.MaxValue)]
    public int ProvinceId { get; set; }

    [Range(1,int.MaxValue)]
    public int WardId { get; set; }

    [Required, MaxLength(500)]
    public string AddressLine { get; set; } = "";

    [Required, MaxLength(200)]
    public string RecipientName { get; set; } = "";

    [Required, MaxLength(20)]
    public string RecipientPhone { get; set; } = "";
}
