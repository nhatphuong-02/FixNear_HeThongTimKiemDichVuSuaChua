using FixNear.Domain.Models.ServiceCatalog;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Areas.Admin.Controllers;

[Area("Admin")]
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "4")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class ManagementController(FixNearDbContext db, ILogger<ManagementController> logger) : Controller
{
    [HttpGet]
    public async Task<IActionResult> Index(string section = "users", string? keyword = null, int page = 1)
    {
        keyword = keyword?.Trim(); if(keyword?.Length > 100 || page < 1) return BadRequest();
        var counts = new Dictionary<string,int> { ["Người dùng"]=await db.User.CountAsync(),["Cửa hàng"]=await db.Shop.CountAsync(),["Yêu cầu sửa chữa"]=await db.RepairRequest.CountAsync(),["Danh mục"]=await db.ServiceCategory.CountAsync(),["Dịch vụ"]=await db.Service.CountAsync(),["Hóa đơn"]=await db.Invoice.CountAsync(),["Thanh toán"]=await db.Payment.CountAsync() };
        const int size=20;
        IQueryable<AdminRow> query;
        switch(section)
        {
            case "users": query=db.User.AsNoTracking().OrderByDescending(u=>u.UserId).Select(u=>new AdminRow { Title = u.FullName, Detail = (u.Email??"")+" · "+(u.Phone??""), Status = (u.RoleType==1?"Khách hàng":u.RoleType==2?(u.ManagerProfile!=null&&u.ManagerProfile.IsPartner?"Đối tác":"Quản lý"):u.RoleType==3?"Kỹ thuật viên":u.RoleType==4?"Quản trị viên":"Chưa xác định")+" / "+(u.Status==1?"Hoạt động":u.Status==2?"Không hoạt động":u.Status==3?"Tạm đình chỉ":u.Status==4?"Bị cấm":"Chưa xác định"), Created = u.CreatedAt, Id = u.UserId });break;
            case "repairs": query=db.RepairRequest.AsNoTracking().OrderByDescending(r=>r.RepairRequestId).Select(r=>new AdminRow { Title = r.Shop.ShopName, Detail = r.Description??"", Status = r.Status==1?"Chờ tiếp nhận":r.Status==2?"Đã tiếp nhận":r.Status==3?"Đã từ chối":r.Status==4?"Đã phân công":r.Status==5?"Đang khảo sát":r.Status==6?"Đã báo giá":r.Status==7?"Đã duyệt báo giá":r.Status==8?"Đang sửa chữa":r.Status==9?"Hoàn thành sửa chữa":r.Status==10?"Đã thanh toán":r.Status==11?"Đã hủy":"Chưa xác định", Created = r.CreatedAt, Id = r.RepairRequestId });break;
            case "categories": query=db.ServiceCategory.AsNoTracking().OrderBy(c=>c.CategoryName).Select(c=>new AdminRow { Title = c.CategoryName, Detail = c.Description??"", Status = c.IsActive?"Hoạt động":"Ngừng hoạt động", Created = c.CreatedAt, Id = c.ServiceCategoryId });break;
            case "services": query=db.Service.AsNoTracking().OrderBy(s=>s.ServiceName).Select(s=>new AdminRow { Title = s.ServiceName, Detail = s.Category.CategoryName+" · "+(s.Description??""), Status = s.IsActive?"Hoạt động":"Ngừng hoạt động", Created = s.CreatedAt, Id = s.ServiceId });break;
            case "invoices": query=db.Invoice.AsNoTracking().OrderByDescending(i=>i.InvoiceId).Select(i=>new AdminRow { Title = i.InvoiceNumber, Detail = i.Shop.ShopName, Amount = i.TotalAmount, Status = i.Status==1?"Chưa thanh toán":i.Status==2?"Đã thanh toán":i.Status==3?"Đã hủy":"Chưa xác định", Created = i.IssuedAt, Id = i.InvoiceId });break;
            case "payments": query=db.Payment.AsNoTracking().OrderByDescending(p=>p.PaymentId).Select(p=>new AdminRow { Title = p.Invoice.InvoiceNumber, Detail = "", Amount = p.Amount, Status = (p.PaymentMethod==1?"Tiền mặt":p.PaymentMethod==3?"Chuyển khoản":"Khác")+" / "+(p.Status==1?"Chờ xác nhận":p.Status==2?"Thành công":p.Status==3?"Thất bại":"Chưa xác định"), Created = p.CreatedAt, Id = p.PaymentId });break;
            default:return NotFound();
        }
        // Keep SQL filtering before projection materialization; only paged records are rendered.
        if(!string.IsNullOrWhiteSpace(keyword)) query=query.Where(r=>r.Title.Contains(keyword)||r.Detail.Contains(keyword));
        var total=await query.CountAsync(); var pages=(int)Math.Ceiling(total/(double)size); page=Math.Min(page,Math.Max(1,pages));
        var rows=await query.Skip((page-1)*size).Take(size).ToListAsync();
        return View(new AdminOverview(counts,section,rows,page,pages,keyword));
    }
    [HttpGet]
    public async Task<IActionResult> Edit(string kind="category", int id=0)
    {
        if(kind is not ("category" or "service")||id<0)return NotFound();
        var model=new CatalogEditModel{Kind=kind,Id=id};
        if(id>0&&kind=="category") {var c=await db.ServiceCategory.AsNoTracking().SingleOrDefaultAsync(c=>c.ServiceCategoryId==id); if(c is null)return NotFound(); model.Name=c.CategoryName;model.Description=c.Description;model.IsActive=c.IsActive;}
        if(id>0&&kind=="service") {var s=await db.Service.AsNoTracking().SingleOrDefaultAsync(s=>s.ServiceId==id);if(s is null)return NotFound();model.Name=s.ServiceName;model.Description=s.Description;model.IsActive=s.IsActive;model.CategoryId=s.CategoryId;}
        return await EditView(model);
    }
    [HttpPost]
    public async Task<IActionResult> Edit(CatalogEditModel model)
    {
        if(model.Kind is not ("category" or "service")||model.Id<0)return BadRequest();
        if(model.Kind=="category"&&model.Description?.Length>500)ModelState.AddModelError(nameof(model.Description),"Mô tả danh mục tối đa 500 ký tự.");
        if(model.Kind=="service"&&(!model.CategoryId.HasValue||!await db.ServiceCategory.AnyAsync(c=>c.ServiceCategoryId==model.CategoryId)))ModelState.AddModelError(nameof(model.CategoryId),"Chọn danh mục hợp lệ.");
        if(!ModelState.IsValid)return await EditView(model);
        try
        {
            if(model.Kind=="category")
            {
                var c=model.Id==0?new ServiceCategory{CreatedAt=DateTime.UtcNow}:await db.ServiceCategory.SingleOrDefaultAsync(c=>c.ServiceCategoryId==model.Id);
                if(c is null)return NotFound(); c.CategoryName=model.Name.Trim();c.Description=model.Description?.Trim();c.IsActive=model.IsActive;if(model.Id==0)db.ServiceCategory.Add(c);
            }
            else
            {
                var s=model.Id==0?new Service{CreatedAt=DateTime.UtcNow}:await db.Service.SingleOrDefaultAsync(s=>s.ServiceId==model.Id);
                if(s is null)return NotFound();s.ServiceName=model.Name.Trim();s.CategoryId=model.CategoryId!.Value;s.Description=model.Description?.Trim();s.IsActive=model.IsActive;if(model.Id==0)db.Service.Add(s);
            }
            await db.SaveChangesAsync();TempData["Notice"]="Đã lưu thay đổi.";return RedirectToAction(nameof(Index),new{section=model.Kind=="category"?"categories":"services"});
        }
        catch(DbUpdateException ex){logger.LogError(ex,"Admin catalog save failed");ModelState.AddModelError("","Không lưu được dữ liệu. Kiểm tra ràng buộc database.");return await EditView(model);}
    }
    private async Task<IActionResult> EditView(CatalogEditModel m){m.Categories=await db.ServiceCategory.AsNoTracking().OrderBy(c=>c.CategoryName).Select(c=>new AdminRow { Title = c.CategoryName, Detail = "", Status = c.IsActive?"Hoạt động":"Ngừng hoạt động", Created = null, Id = c.ServiceCategoryId }).ToListAsync();return View("Edit",m);}
}
