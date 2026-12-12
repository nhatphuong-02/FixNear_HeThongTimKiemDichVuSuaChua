using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.Security;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1,2,3,4")]
[ResponseCache(NoStore=true,Location=ResponseCacheLocation.None)]
public sealed class LookupController(FixNearDbContext db):Controller
{
    private sealed class Choice { public int Value {get;init;} public string Name {get;init;}=""; public decimal? Amount {get;init;} public DateTime? StartUtc {get;init;} }
    [HttpGet] public async Task<IActionResult> Index(string key,int? shopId,int? repairRequestId,int? provinceId,string? keyword)
    {
        if(!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier),out var uid)||!int.TryParse(User.FindFirstValue(ClaimTypes.Role),out var role))return Forbid();
        keyword=keyword?.Trim(); if(keyword?.Length>100)return BadRequest();
        var memberships=Access.Shops(db,uid); var managed=memberships.Select(m=>m.ShopId);
        var associated=db.TechnicianShop.Where(t=>t.Technician.UserId==uid&&t.Status==TechnicianShopStatus.Active&&t.LeftAt==null).Select(t=>t.ShopId);
        var shops=db.Shop.AsNoTracking().Where(s=>role==4||role==2&&managed.Contains(s.ShopId)||role==3&&associated.Contains(s.ShopId));
        var shopIds=shops.Where(s=>!shopId.HasValue||s.ShopId==shopId).Select(s=>s.ShopId);
        var repairs=db.RepairRequest.AsNoTracking().Where(r=>role==4||role==1&&r.Customer.UserId==uid||role==2&&memberships.Any(m=>m.ShopId==r.ShopId&&r.CreatedAt>=m.JoinedAt)||role==3&&r.RepairAssignment.Any(a=>a.Technician.UserId==uid));
        repairs=repairs.Where(r=>(!shopId.HasValue||r.ShopId==shopId)&&(!repairRequestId.HasValue||r.RepairRequestId==repairRequestId));
        var repairIds=repairs.Select(r=>r.RepairRequestId);
        // Query only named choices within the caller's authorized shop/repair scope.
        IQueryable<Choice>? q=key switch {
            "ownerShopId" when role==2=>shops.Where(s=>memberships.Any(m=>m.ShopId==s.ShopId&&m.ShopRole==ShopRole.Owner)).Select(s=>new Choice{Value=s.ShopId,Name=s.ShopName}),
            "pendingManagerUserId" when role==2&&shopId.HasValue=>db.ShopMember.Where(m=>m.ShopId==shopId&&m.ShopRole==ShopRole.Manager&&m.Status==ShopMemberStatus.Active&&m.LeftAt==null&&m.Manager.User.Status==2&&!m.Manager.IsPartner&&memberships.Any(o=>o.ShopId==m.ShopId&&o.ShopRole==ShopRole.Owner)).Select(m=>new Choice{Value=m.Manager.UserId,Name=m.Manager.User.FullName+" · "+m.Manager.User.Email}).Distinct(),
            "formerManagerUserId" when role==2&&shopId.HasValue=>db.ShopMember.Where(m=>m.ShopId==shopId&&m.ShopRole==ShopRole.Manager&&m.LeftAt!=null&&!m.Manager.IsPartner&&(m.Manager.User.Status==1||m.Manager.User.Status==2)&&!db.ShopMember.Any(a=>a.ManagerId==m.ManagerId&&a.LeftAt==null)&&memberships.Any(o=>o.ShopId==m.ShopId&&o.ShopRole==ShopRole.Owner)).Select(m=>new Choice{Value=m.Manager.UserId,Name=m.Manager.User.FullName+" · "+m.Manager.User.Email}).Distinct(),
            "managerUserId" when role==2&&shopId.HasValue=>db.ShopMember.Where(m=>m.ShopId==shopId&&m.ShopRole==ShopRole.Manager&&memberships.Any(o=>o.ShopId==m.ShopId&&o.ShopRole==ShopRole.Owner)).Select(m=>new Choice{Value=m.Manager.UserId,Name=m.Manager.User.FullName+" · "+m.Manager.User.Email}).Distinct(),
            "shopId"=>shops.Select(s=>new Choice{Value=s.ShopId,Name=s.ShopName}),
            "serviceId" or "serviceIds" or "serviceRefId"=>db.Service.Where(s=>s.IsActive&&s.Category.IsActive).Select(s=>new Choice{Value=s.ServiceId,Name=s.ServiceName+" · "+s.Category.CategoryName}),
            "categoryId" or "serviceCategoryId"=>db.ServiceCategory.Where(c=>c.IsActive).Select(c=>new Choice{Value=c.ServiceCategoryId,Name=c.CategoryName}),
            "provinceId"=>db.Province.Select(p=>new Choice{Value=p.ProvinceId,Name=p.ProvinceName}),
            "wardId" when provinceId.HasValue=>db.Ward.Where(w=>w.ProvinceId==provinceId).Select(w=>new Choice{Value=w.WardId,Name=w.WardName}),
            "addressId" when role==1=>db.Address.Where(a=>a.Customer!=null&&a.Customer.UserId==uid&&!a.IsLocked).Select(a=>new Choice{Value=a.AddressId,Name=a.AddressLine+", "+a.Ward.WardName+", "+a.Province.ProvinceName}),
            "repairRequestId"=>repairs.Select(r=>new Choice{Value=r.RepairRequestId,Name=r.Shop.ShopName+" · "+r.Customer.User.FullName+" · "+(r.Description??"Sửa chữa")}),
            "assignmentId" or "repairAssignmentId"=>db.RepairAssignment.Where(a=>repairIds.Contains(a.RepairRequestId)&&(role!=3||a.Technician.UserId==uid)).Select(a=>new Choice{Value=a.RepairAssignmentId,Name=a.Technician.User.FullName+" · "+(a.RepairRequest.Description??"Sửa chữa")}),
            "technicianId" when role is 2 or 3 or 4=>db.TechnicianShop.Where(t=>shopIds.Contains(t.ShopId)&&t.Status==TechnicianShopStatus.Active&&t.LeftAt==null&&t.Technician.IsVerified&&t.Technician.User.Status==1).Select(t=>new Choice{Value=t.TechnicianId,Name=t.Technician.User.FullName}).Distinct(),
            "shopServiceId"=>db.ShopService.Where(s=>shopIds.Contains(s.ShopId)).Select(s=>new Choice{Value=s.ShopServiceId,Name=s.Service.ServiceName+" · "+s.Shop.ShopName}),
            "servicePriceId"=>db.ServicePrice.Where(p=>shopIds.Contains(p.ShopService.ShopId)).Select(p=>new Choice{Value=p.ServicePriceId,Name=p.ShopService.Service.ServiceName,Amount=p.Price}),
            "repairItemId" or "repairItemRefId" when role is 2 or 3 or 4=>db.RepairItem.Where(i=>i.IsActive).Select(i=>new Choice{Value=i.RepairItemId,Name=i.ItemName}),
            "repairPartId" or "repairPartRefId" when role is 2 or 3 or 4=>db.RepairPart.Where(i=>i.IsActive).Select(i=>new Choice{Value=i.RepairPartId,Name=i.PartName}),
            "shopRepairItemId"=>db.ShopRepairItem.Where(i=>shopIds.Contains(i.ShopId)).Select(i=>new Choice{Value=i.ShopRepairItemId,Name=i.RepairItem.ItemName+" · "+i.Shop.ShopName}),
            "shopRepairPartId"=>db.ShopRepairPart.Where(i=>shopIds.Contains(i.ShopId)).Select(i=>new Choice{Value=i.ShopRepairPartId,Name=i.RepairPart.PartName+" · "+i.Shop.ShopName}),
            "shopMemberId" when role is 2 or 4=>db.ShopMember.Where(m=>shopIds.Contains(m.ShopId)).Select(m=>new Choice{Value=m.ShopMemberId,Name=m.Manager.User.FullName+" · "+m.Shop.ShopName}),
            "technicianShopId"=>db.TechnicianShop.Where(t=>shopIds.Contains(t.ShopId)&&(role!=3||t.Technician.UserId==uid)).Select(t=>new Choice{Value=t.TechnicianShopId,Name=t.Technician.User.FullName+" · "+t.Shop.ShopName}),
            "invitationId" when role is 2 or 3 or 4=>db.TechnicianShopInvitation.Where(i=>role==4||role==2&&shopIds.Contains(i.ShopId)||role==3&&i.Technician!=null&&i.Technician.UserId==uid).Select(i=>new Choice{Value=i.InvitationId,Name=i.Shop.ShopName+" · "+i.Email}),
            "imageId" or "shopImageId"=>db.ShopImage.Where(i=>shopIds.Contains(i.ShopId)).Select(i=>new Choice{Value=i.ShopImageId,Name=i.Shop.ShopName+" · "+(i.Caption??"Ảnh cửa hàng")+" · "+i.DisplayOrder.ToString()}),
            "quoteId"=>db.Quote.Where(q=>repairIds.Contains(q.RepairRequestId)&&(role!=1||q.Status!=1)&&(role!=3||q.Technician.UserId==uid)).Select(q=>new Choice{Value=q.QuoteId,Name=q.QuoteNumber+" · "+q.RepairRequest.Shop.ShopName}),
            "repairScheduleId" or "scheduleId"=>db.RepairSchedule.Where(s=>repairIds.Contains(s.RepairRequestId)&&(role!=3||(s.Technician.UserId==uid && s.CustomerConfirmedAt!=null))).Select(s=>new Choice{Value=s.RepairScheduleId,Name=s.RepairRequest.Shop.ShopName+" · "+s.Technician.User.FullName,StartUtc=s.StartTime}),
            _=>null
        };
        if(q==null)return Json(Array.Empty<Choice>());
        // Choice is projected into member-init to permit EF translation of filtering and ordering.
        if(!string.IsNullOrEmpty(keyword))q=q.Where(x=>x.Name.Contains(keyword));
        var rows = await q.OrderBy(x => x.Name).Take(200).ToListAsync();
        // Chỉ định dạng nhãn sau khi SQL đã giới hạn kết quả. Giá trị khóa giữ nguyên.
        var culture = System.Globalization.CultureInfo.GetCultureInfo("vi-VN");
        return Json(rows.Select(x => new
        {
            value = x.Value,
            name = x.Name + (x.Amount.HasValue ? " · " + x.Amount.Value.ToString("N0", culture) + " đ" : "")
                + (x.StartUtc.HasValue ? " · " + x.StartUtc.Value.AddHours(7).ToString("dd/MM/yyyy HH:mm", culture) : "")
        }));
    }
}
