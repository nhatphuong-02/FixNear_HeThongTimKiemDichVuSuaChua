using System.Security.Claims;

namespace FixNear.Web.ViewModels;

public sealed record WorkflowPage(string Key, string Title, string Description, string Icon, int? Kind = null);

public static class WorkflowPages
{
    public static IReadOnlyList<WorkflowPage> ForUser(ClaimsPrincipal user)
    {
        if (user.IsInRole("2") && user.FindFirst("fixnear_partner")?.Value == "true")
        {
            return new WorkflowPage[]
            {
                new("open", "Mở cửa hàng", "Đăng ký thêm cửa hàng thuộc sở hữu của bạn.", "shop-window"),
                new("verification", "Xác minh cửa hàng", "Cập nhật hồ sơ và gửi tài liệu xét duyệt.", "file-earmark-check", 1),
                new("managers", "Tài khoản quản lý", "Tạo, kích hoạt hoặc khôi phục tài khoản quản lý.", "people"),
                new("transfer", "Chuyển nhượng cửa hàng", "Gửi và tiếp nhận yêu cầu chuyển nhượng.", "arrow-left-right", 3),
                new("closure", "Đóng cửa hàng", "Gửi yêu cầu đóng cửa hàng vĩnh viễn.", "door-closed", 4),
                new("operational", "Trạng thái hoạt động", "Tạm ngừng hoặc mở lại cửa hàng.", "toggle-on"),
                new("history", "Lịch sử hồ sơ", "Xem hồ sơ đã gửi và lịch sử xét duyệt.", "clock-history")
            };
        }

        if (user.IsInRole("3"))
        {
            return new WorkflowPage[]
            {
                new("verification", "Xác minh kỹ thuật viên", "Nộp hồ sơ chuyên môn và theo dõi xét duyệt.", "file-earmark-check", 2),
                new("history", "Lịch sử hồ sơ", "Xem lịch sử xét duyệt hồ sơ chuyên môn.", "clock-history")
            };
        }

        if (user.IsInRole("4"))
        {
            return new WorkflowPage[]
            {
                new("verification", "Xác minh cửa hàng", "Xét duyệt hồ sơ cửa hàng.", "shop", 1),
                new("technician", "Xác minh kỹ thuật viên", "Xét duyệt hồ sơ chuyên môn.", "person-check", 2),
                new("specializations", "Cập nhật chuyên môn", "Xét duyệt đề nghị thay đổi chuyên môn và minh chứng.", "tools", 5),
                new("transfer", "Chuyển nhượng cửa hàng", "Xét duyệt chuyển nhượng.", "arrow-left-right", 3),
                new("closure", "Đóng cửa hàng", "Xét duyệt yêu cầu đóng cửa hàng.", "door-closed", 4),
                new("history", "Lịch sử hồ sơ", "Tra cứu các hồ sơ và quyết định xử lý.", "clock-history")
            };
        }

        return Array.Empty<WorkflowPage>();
    }
}
