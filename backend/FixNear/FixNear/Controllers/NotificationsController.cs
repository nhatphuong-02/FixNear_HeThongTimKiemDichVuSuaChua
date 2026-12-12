using FixNear.Web.Security;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class NotificationsController : Controller
{
    [HttpGet] public IActionResult Index() => View();
}
