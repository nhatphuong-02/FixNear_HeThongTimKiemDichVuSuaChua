namespace FixNear.Web.ViewModels;
public sealed class ProfileViewModel
{
    public string FullName { get; set; } = "";
    public int RoleType { get; set; }
    public bool IsPartner {get;set;}
    public string? Email { get; set; }
    public string? Phone { get; set; }
    public string? AvatarUrl { get; set; }
    public DateOnly? DateOfBirth { get; set; }
    public bool? Gender { get; set; }
    public int? ExperienceYears { get; set; }
    public string? Introduction { get; set; }
    public decimal? RatingAverage { get; set; }
    public int? OpenSpecializationRequestId { get; set; }
    public List<int> ServiceIds { get; set; } = new();
    public List<ProfileServiceChoice> Services { get; set; } = new();
    public string RoleName => RoleType switch { 1 => "Khách hàng", 2 => IsPartner ? "Đối tác / Chủ cửa hàng" : "Quản lý cửa hàng", 3 => "Kỹ thuật viên", 4 => "Quản trị viên", _ => "Tài khoản" };
}
public sealed record ProfileServiceChoice(int Id, string Name, bool IsActive);
