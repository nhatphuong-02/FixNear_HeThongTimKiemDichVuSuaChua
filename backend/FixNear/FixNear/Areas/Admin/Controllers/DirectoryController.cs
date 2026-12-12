using FixNear.Domain.Enums;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Areas.Admin.Controllers;

[Area("Admin")]
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class DirectoryController(FixNearDbContext db) : Controller
{
    private static string Date(DateTime? value) => value?.AddHours(7).ToString("dd/MM/yyyy HH:mm") ?? "Chưa cập nhật";
    private static string AccountStatus(int status) => status switch
    {
        1 => "Hoạt động", 2 => "Không hoạt động", 3 => "Tạm đình chỉ", 4 => "Bị cấm", _ => "Chưa xác định"
    };
    private static string ShopStatus(int status) => status switch
    {
        1 => "Hoạt động", 2 => "Ngừng hoạt động", 3 => "Tạm đình chỉ", 4 => "Chờ xác minh",
        5 => "Đang đóng cửa", 6 => "Đã đóng cửa", _ => "Chưa xác định"
    };
    private static string RoleLabel(int role, bool partner) => role switch
    {
        1 => "Khách hàng", 2 => partner ? "Đối tác" : "Quản lý cửa hàng", 3 => "Kỹ thuật viên",
        4 => "Quản trị viên", _ => "Chưa xác định"
    };
    private static string KindLabel(RequestKind kind) => (int)kind switch
    {
        1 => "Xác minh cửa hàng", 2 => "Xác minh kỹ thuật viên", 3 => "Chuyển nhượng", 4 => "Đóng cửa hàng", 5 => "Cập nhật chuyên môn", _ => "Chưa xác định"
    };
    private static string StateLabel(RequestState state) => (int)state switch
    {
        1 => "Bản nháp", 2 => "Chờ người nhận", 3 => "Chờ quản trị viên duyệt", 4 => "Cần bổ sung",
        5 => "Hoàn tất", 6 => "Từ chối", 7 => "Đã hủy", _ => "Chưa xác định"
    };

    // Chỉ đọc các trường được phép hiển thị; không lấy mật khẩu, token hoặc tài liệu riêng tư.
    [HttpGet]
    public async Task<IActionResult> Detail(string section, int id)
    {
        if (id <= 0) return NotFound();
        var groups = new List<AdminDirectoryGroup>();
        var specializations = new List<string>();
        var requests = db.PartnerRequests.AsNoTracking();
        string title, subtitle;
        switch (section)
        {
            case "users":
                var user = await db.User.AsNoTracking().Where(u => u.UserId == id)
                    .Select(u => new { u.FullName, u.Email, u.Phone, u.RoleType, u.Status, u.CreatedAt, u.LastLoginAt,
                        Partner = u.ManagerProfile != null && u.ManagerProfile.IsPartner }).SingleOrDefaultAsync();
                if (user is null) return NotFound();
                title = user.FullName;
                subtitle = RoleLabel(user.RoleType, user.Partner);
                groups.Add(new("Thông tin tài khoản", [new("Họ và tên", title), new("Email", user.Email), new("Số điện thoại", user.Phone), new("Vai trò", subtitle)]));
                groups.Add(new("Trạng thái tài khoản", [new("Trạng thái", AccountStatus(user.Status)), new("Ngày tạo", Date(user.CreatedAt)), new("Đăng nhập gần nhất", Date(user.LastLoginAt))]));
                requests = requests.Where(r => r.SubmittedByUserId == id || r.RecipientUserId == id);
                break;
            case "technicians":
                var tech = await db.TechnicianProfile.AsNoTracking().Where(t => t.TechnicianId == id)
                    .Select(t => new { t.User.FullName, t.User.Email, t.User.Phone, t.User.Status, t.ExperienceYears, t.Introduction, t.IsVerified, t.CreatedAt, t.RatingAverage,
                        Services = t.TechnicianSpecialization.Select(s => s.Service.ServiceName).ToList() }).SingleOrDefaultAsync();
                if (tech is null) return NotFound();
                title = tech.FullName;
                subtitle = tech.IsVerified ? "Đã xác minh" : "Chưa xác minh";
                groups.Add(new("Thông tin kỹ thuật viên", [new("Họ và tên", title), new("Email", tech.Email), new("Số điện thoại", tech.Phone), new("Giới thiệu", tech.Introduction), new("Kinh nghiệm", tech.ExperienceYears.HasValue ? $"{tech.ExperienceYears} năm" : null)]));
                groups.Add(new("Trạng thái hồ sơ", [new("Xác minh", subtitle), new("Trạng thái tài khoản", AccountStatus(tech.Status)), new("Ngày đăng ký", Date(tech.CreatedAt)), new("Đánh giá", tech.RatingAverage > 0 ? tech.RatingAverage.ToString("0.##", System.Globalization.CultureInfo.GetCultureInfo("vi-VN")) + "/5" : "Chưa có đánh giá")]));
                specializations = tech.Services;
                requests = requests.Where(r => r.TechnicianId == id);
                break;
            default:
                return NotFound();
        }
        var history = await requests.OrderByDescending(r => r.CreatedAt).Take(50)
            .Select(r => new { r.PartnerRequestId, r.Kind, r.State, r.CreatedAt }).ToListAsync();
        return View(new AdminDirectoryPage(section, title, subtitle, groups, specializations,
            history.Select(r => new AdminDirectoryRequest(r.PartnerRequestId, KindLabel(r.Kind), StateLabel(r.State), r.CreatedAt)).ToList()));
    }
}
