using System.Security.Claims;
using FixNear.Features.Customers.DTOs;
using FixNear.Features.Customers.Interfaces;
using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore=true,Location=ResponseCacheLocation.None)]
public sealed class AddressesController(ICustomerService customers):Controller
{
    private int Uid=>int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
    [HttpGet] public async Task<IActionResult> Index()=>View(await customers.GetAddressesAsync(Uid));
    [HttpGet] public async Task<IActionResult> Edit(int? id){ViewBag.AddressId=id;if(id==null)return View(new AddressRequestDto());var a=(await customers.GetAddressesAsync(Uid)).FirstOrDefault(x=>x.AddressId==id&&!x.IsLocked);if(a==null)return NotFound();return View(new AddressRequestDto{ProvinceId=a.ProvinceId,WardId=a.WardId,AddressLine=a.AddressLine,RecipientName=a.RecipientName??"",RecipientPhone=a.RecipientPhone??""});}
    [HttpPost] public async Task<IActionResult> Edit(int? id,AddressRequestDto model){ViewBag.AddressId=id;if(!ModelState.IsValid)return View(model);try{if(id.HasValue)await customers.ReplaceAddressAsync(Uid,id.Value,model);else await customers.CreateAddressesAsync(Uid,model);TempData["AddressMessage"]="Đã lưu địa chỉ.";return RedirectToAction(nameof(Index));}catch(Exception ex) when(ex is ArgumentException or InvalidOperationException or KeyNotFoundException){ModelState.AddModelError("","Không thể lưu địa chỉ. Kiểm tra tỉnh/thành, phường/xã và thông tin liên hệ.");return View(model);}}
    [HttpPost] public async Task<IActionResult> Default(int id){try{await customers.SetDefaultAddressAsync(Uid,id);TempData["AddressMessage"]="Đã đặt địa chỉ mặc định.";}catch(Exception ex) when(ex is ArgumentException or InvalidOperationException or KeyNotFoundException){TempData["AddressMessage"]="Không thể chọn địa chỉ này.";}return RedirectToAction(nameof(Index));}
}
