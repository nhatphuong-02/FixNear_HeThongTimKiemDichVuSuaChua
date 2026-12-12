using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Features.Customers.DTOs;
using FixNear.Features.Customers.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore=true,Location=ResponseCacheLocation.None)]
public class BookingController(FixNearDbContext db, ICustomerService customers):Controller
{
    private int Uid=>int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
    private async Task<BookingPage?> PageAsync(CreateRepairRequestDto request)
    {
        var service=await db.ShopService.AsNoTracking().Where(s=>s.ShopId==request.ShopId && s.ServiceId==request.ServiceId && s.IsActive && s.Service.IsActive && s.Service.Category.IsActive && s.Shop.IsVerified && s.Shop.Status==(int)ShopStatus.Active).Select(s=>new { Shop=s.Shop.ShopName, Service=s.Service.ServiceName, TravelFee=s.Shop.TravelFee }).FirstOrDefaultAsync();
        if(service==null)return null;
        var platformFee=await db.PlatformFeeSettings.Where(f=>f.Id==1).Select(f=>(decimal?)f.Amount).SingleOrDefaultAsync()??0m;
        return new BookingPage(service.Shop,service.Service,request,(await customers.GetAddressesAsync(Uid)).Where(a=>!a.IsLocked).ToList(),service.TravelFee,platformFee);
    }
    [HttpGet] public async Task<IActionResult> Index(int shopId,int serviceId)
    {
        var model=await PageAsync(new CreateRepairRequestDto{ShopId=shopId,ServiceId=serviceId,RepairMethod=2}); return model==null?NotFound():View(model);
    }
    [HttpPost] public async Task<IActionResult> Index([Bind(Prefix="Request")] CreateRepairRequestDto request)
    {
        var model=await PageAsync(request); if(model==null)return NotFound();
        if(!ModelState.IsValid)return View(model);
        try { var id=await customers.CreateRepairRequestAsync(Uid,request); TempData["RecordMessage"]="Đã gửi lịch mong muốn. Cửa hàng sẽ tiếp nhận và xác nhận."; return RedirectToAction("Detail","Records",new{id}); }
        catch(Exception ex) when(ex is ArgumentException or InvalidOperationException or KeyNotFoundException) { ModelState.AddModelError("",ex.Message);return View(model); }
    }
}
