using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore=true, Location=ResponseCacheLocation.None)]
public sealed class V8Controller : Controller
{
    private static readonly Dictionary<string,(string Title,string Roles)> Pages = new()
    {
        ["complaints"]=("Khiếu nại", "124"), ["warranties"]=("Phiếu bảo hành", "124"),
        ["warranty-requests"]=("Yêu cầu bảo hành", "1234"), ["policies"]=("Chính sách bảo hành", "24"),
        ["proposals"]=("Đề xuất danh mục", "24"), ["travel"]=("Phí di chuyển", "24"),
        ["platform"]=("Phí nền tảng", "4"), ["settlements"]=("Đối soát phí nền tảng", "24"),
        ["revenue"]=("Thống kê doanh thu", "24"), ["shifts"]=("Ca làm việc kỹ thuật viên", "23"),
        ["catalog"]=("Danh mục hệ thống", "4"), ["admin-dashboard"]=("Tổng quan quản trị", "4"),
        ["admin-technicians"]=("Quản lý kỹ thuật viên", "4"),
        ["admin-users"]=("Quản lý tài khoản", "4"), ["activity"]=("Nhật ký hoạt động", "4"),
        ["audit"]=("Nhật ký quản trị", "4"), ["media"]=("Logo và hình ảnh cửa hàng", "2"),
        ["devices"]=("Thiết bị nhận thông báo", "1234"), ["quote-versions"]=("Phiên bản báo giá", "1234"),
        ["quote-edit"]=("Chỉnh sửa báo giá nháp", "2")
    };
    [HttpGet]
    public IActionResult Index(string id="complaints", int? recordId=null, int? shopId=null, int? requestId=null, bool create=false)
    {
        if(!Pages.TryGetValue(id,out var page))return NotFound();
        if(!page.Roles.Any(r=>User.IsInRole(r.ToString())))return Forbid(WebAuthentication.Scheme);
        if (id == "admin-dashboard")
            return RedirectToAction("Index", "Dashboard", new { area = "Admin" });
        // Giữ các URL cũ nhưng đưa người dùng tới trang chuyên biệt V13.
        if (id == "warranties")
            return recordId.HasValue
                ? RedirectToAction("Detail", "WarrantyWeb", new { id = recordId })
                : RedirectToAction("Index", "WarrantyWeb", new { requestId, shopId });
        if (id == "warranty-requests")
            return recordId.HasValue
                ? RedirectToAction("RequestDetail", "WarrantyWeb", new { id = recordId })
                : RedirectToAction("Requests", "WarrantyWeb", new { shopId });
        if (id == "travel" && User.IsInRole("2"))
            return RedirectToAction("Travel", "ShopSettings", new { shopId });
        if (id == "shifts")
            return RedirectToAction("Shifts", "MyShops", new { shopId, technicianId = Request.Query["technicianId"].ToString() });
        if (id == "platform")
            return RedirectToAction("Platform", "ShopSettings");
        if (id == "policies")
            return RedirectToAction("Policies", "WarrantyWeb", new { shopId });
        ViewBag.Module=id; ViewBag.Title=page.Title; ViewBag.RecordId=recordId; ViewBag.ShopId=shopId; ViewBag.RequestId=requestId; ViewBag.Create=create;
        return View();
    }
}
