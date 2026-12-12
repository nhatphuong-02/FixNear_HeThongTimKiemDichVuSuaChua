using FixNear.Web.Security;
using FixNear.Web.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Areas.Technician.Controllers;

[Area("Technician")]
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "3")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class DashboardController(WebOperationCatalog catalog) : Controller
{
    [HttpGet]
    public IActionResult Index(string? operation = null, int? shopId = null, int? serviceId = null, int? repairRequestId = null, int? conversationId = null)
    {
        if (!string.IsNullOrWhiteSpace(operation))
            return RedirectToAction("Operation", "Work", new { area = "", id = operation, shopId, serviceId, repairRequestId, conversationId });
        return View(catalog.ForUser(User));
    }
}
