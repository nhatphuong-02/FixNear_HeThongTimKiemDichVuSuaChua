using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;

namespace FixNear.Controllers;

public class ShopWebController : Controller
{
    public override void OnActionExecuting(ActionExecutingContext context)
    {
        if (User.IsInRole("4"))
        {
            context.Result = RedirectToAction("Index", "Dashboard", new { area = "Admin" });
            return;
        }
        base.OnActionExecuting(context);
    }

    [HttpGet]
    public IActionResult Index(int? serviceId)
    {
        if (User.IsInRole("3")) return RedirectToAction("Index", "MyShops");
        ViewBag.ServiceId = serviceId;
        return View();
    }

    [HttpGet]
    public IActionResult Detail(int id) => id > 0 ? View(id) : NotFound();
}
