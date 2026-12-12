namespace FixNear.Web.ViewModels;

public sealed record ShopSettingChoice(int Id, string Name, bool CanEdit);

public sealed record ShopSettingsPage(IReadOnlyList<ShopSettingChoice> Shops, int? ShopId);
