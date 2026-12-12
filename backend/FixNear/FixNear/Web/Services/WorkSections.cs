namespace FixNear.Web.Services;

public sealed record WorkSection(string Key, string Title, string Icon, IReadOnlyList<WebOperation> Operations);

// Presentation-only grouping; API role and resource checks remain authoritative.
public static class WorkSections
{
    public static string Key(WebOperation op)
    {
        var name = op.Id.Split('.')[0];
        return name switch
        {
            "Notification" => "notifications",
            "Messaging" or "MessageAttachment" => "chat",
            "AccountSecurity" => "security",
            "Customer" when op.Id.Contains("Address") => "addresses",
            "Customer" when op.Id.Contains("Profile") => "profile",
            "Technician" when op.Id.Contains("Profile") => "profile",
            "Locations" => "locations",
            "Service" or "ServiceCategory" or "ShopDiscovery" or "ShopPublic" => "discover",
            "Customer" or "CustomerRepairQuery" or "ShopRepairSearch" => "repairs",
            "Manager" when op.Id.Contains("Schedule") => "schedules",
            "Manager" when op.Id.Contains("Service") => "services",
            "Manager" when op.Id.Contains("Image") => "shops",
            "Manager" => "repairs",
            "Shop" when op.Id.Contains("Invitation") || op.Id.Contains("Technician") || op.Id.Contains("Member") => "team",
            "Shop" => "shops",
            "ShopRepairItem" or "ShopRepairPart" or "RepairItem" => "inventory",
            "TechnicianInvitation" => "team",
            "Technician" when op.Id.Contains("Schedule") => "schedules",
            "Technician" => "shops",
            "TechnicianAssignment" or "TechnicianAssignmentSearch" or "TechnicianRepair" or "TechnicianSurveyRead" => "jobs",
            "UpcomingSchedules" => "schedules",
            "Quote" or "CustomerQuoteList" or "ManagerQuoteList" => "quotes",
            "Invoice" or "CustomerInvoiceLookup" => "invoices",
            "Payment" or "PaymentConfirmation" or "BillingWorkflow" or "ManagerBillingLookup" or "TechnicianBillingRead" => "payments",
            "Review" => "reviews",
            _ => "other"
        };
    }
    private static readonly (string Key, string Title, string Icon)[] Definitions =
    [
        ("repairs", "Yêu cầu sửa chữa", "clipboard-check"), ("jobs", "Công việc sửa chữa", "tools"),
        ("shops", "Quản lý cửa hàng", "shop"), ("team", "Thành viên và lời mời", "people"),
        ("services", "Dịch vụ và bảng giá", "tags"), ("inventory", "Hạng mục và linh kiện", "box-seam"),
        ("schedules", "Lịch sửa chữa", "calendar-event"), ("quotes", "Báo giá", "file-earmark-text"),
        ("invoices", "Hóa đơn", "receipt"), ("payments", "Thanh toán và nghiệm thu", "credit-card"),
        ("reviews", "Đánh giá", "star"), ("discover", "Khám phá dịch vụ và cửa hàng", "search"),
        ("other", "Chức năng khác", "grid"), ("profile", "Hồ sơ cá nhân", "person"),
        ("addresses", "Địa chỉ của tôi", "geo-alt"), ("security", "Bảo mật tài khoản", "shield-lock"),
        ("locations", "Tra cứu địa chỉ", "map"), ("notifications", "Thông báo", "bell"), ("chat", "Tin nhắn", "chat-dots")
    ];
    public static IReadOnlyList<WorkSection> Build(IEnumerable<WebOperation> operations) => Definitions
        .Select(d => new WorkSection(d.Key, d.Title, d.Icon, operations.Where(o => Key(o) == d.Key).ToArray()))
        .Where(s => s.Operations.Count > 0).ToArray();
    public static bool IsAccount(string key) => key is "profile" or "addresses" or "security" or "locations";
    public static bool IsDedicated(string key) => key is "notifications" or "chat";
}
