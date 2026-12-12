namespace FixNear.Domain.Models.Shops;

public sealed class ShopMedia
{
    public int Id { get; set; }
    public int ShopId { get; set; }
    public int? ShopImageId { get; set; }
    public Guid Token { get; set; }
    public bool IsLogo { get; set; }
    public string ContentType { get; set; } = "";
    public byte[] Content { get; set; } = [];
    public DateTime CreatedAt { get; set; }
}
