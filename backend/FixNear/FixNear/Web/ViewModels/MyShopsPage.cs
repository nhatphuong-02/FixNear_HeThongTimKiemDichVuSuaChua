namespace FixNear.Web.ViewModels;

public sealed record MyShopRow(int Id, string Name, string? Phone, string? Description, string Role, bool? IsVerified)
{
    public string? LogoUrl { get; init; }
    public string? CoverUrl { get; init; }
}

public sealed record MyShopsPage(bool IsManager, IReadOnlyList<MyShopRow> Shops);
public sealed record ShopManagementChoice(int Id, string Name, bool IsOwner);
public sealed record ShopManagementPage(IReadOnlyList<ShopManagementChoice> Shops, ShopManagementChoice? Selected);
