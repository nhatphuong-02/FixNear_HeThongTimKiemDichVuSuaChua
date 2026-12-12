namespace FixNear.Web.ViewModels;
public sealed record RoleHomeJob(int Id, string Shop, string Customer, string Description, int Status, int? AssignmentStatus);
public sealed record RoleHomePage(int ShopCount, int PendingCount, int ActiveCount, int FinishedCount, IReadOnlyList<RoleHomeJob> Jobs)
{
    public int PendingWarrantyCount { get; init; }
    public IReadOnlyList<RevenueBucket> Revenue { get; init; } = Array.Empty<RevenueBucket>();
}
public sealed record RevenueBucket(string Label, decimal Amount);
