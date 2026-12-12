using FixNear.Web.Security;
using FixNear.Web.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class WorkController(WebOperationCatalog catalog) : Controller
{
    [HttpGet]
    public IActionResult Index() => User.IsInRole("4")
        ? RedirectToAction("Index", "Dashboard", new { area = "Admin" })
        : View(WorkSections.Build(catalog.ForUser(User)));

    [HttpGet]
    public IActionResult Section(string id)
    {
        if (User.IsInRole("2") && id == "team") return RedirectToAction("Team", "MyShops", new { shopId = Request.Query["shopId"].ToString() });
        if (User.IsInRole("2") && (id is "services" or "inventory"))
            return RedirectToAction("Catalog", "MyShops", new { kind = id, shopId = Request.Query["shopId"].ToString() });
        if (User.IsInRole("3") && (id is "team" or "invitations")) return RedirectToAction("Invitations", "MyShops");
        if (id is "repairs" or "jobs") return RedirectToAction("Index", "Records");
        if (id == "addresses") return RedirectToAction("Index", "Addresses");
        if (id is "invoices" or "payments" or "reviews" or "completions") return RedirectToAction("Index", "Ledger", new { kind=id });
        if (id == "quotes") return RedirectToAction("Quotes", "Records");
        if (id == "profile" || id == "security") return RedirectToAction("Index", "Profile");
        if (id == "notifications") return RedirectToAction("Index", "Notifications");
        if (id == "chat") return RedirectToAction("Index", "Chat");
        if (id == "schedules") return User.IsInRole("3") ? RedirectToAction("Shifts", "MyShops") : RedirectToAction("Index", "ScheduleWeb");
        var section = WorkSections.Build(catalog.ForUser(User)).FirstOrDefault(s => s.Key == id);
        return section is null ? NotFound() : View(section);
    }

    [HttpGet]
    public IActionResult Operation(string id)
    {
        // Các thao tác kỹ thuật viên sử dụng trang chuyên biệt thay cho form sinh từ API.
        if (User.IsInRole("3"))
        {
            var technicianOperation = id switch
            {
                "TechnicianRepair.StartSurvey" => "start-survey",
                "TechnicianRepair.CompleteSurvey" or "TechnicianSurveyRead.Get" => "survey",
                "Quote.CreateQuote" => "quote",
                "TechnicianRepair.StartRepair" => "start-repair",
                "TechnicianRepair.RecordPartUsage" => "parts",
                "TechnicianRepair.CompleteRepair" => "complete",
                "TechnicianAssignment.GetAssignment" => "assignment",
                "TechnicianAssignment.AcceptAssignment" => "accept",
                "TechnicianAssignment.RejectAssignment" => "reject",
                _ => null
            };
            if (technicianOperation != null)
            {
                int.TryParse(Request.Query["repairRequestId"], out var repairId);
                int.TryParse(Request.Query["assignmentId"], out var assignmentId);
                if (repairId <= 0 && assignmentId <= 0) return RedirectToAction("Index", "Records");
                return RedirectToAction("Index", "TechnicianWork", new { operation = technicianOperation, repairRequestId = repairId, assignmentId });
            }
            if (id == "TechnicianBillingRead.Get")
            {
                if (!int.TryParse(Request.Query["repairRequestId"], out var billingRequest) || billingRequest <= 0)
                    return RedirectToAction("Index", "Records");
                return RedirectToAction("Index", "Ledger", new { kind = "invoices", requestId = billingRequest });
            }
            if (id is "TechnicianAssignment.GetMyAssignments" or "TechnicianAssignmentSearch.Search")
                return RedirectToAction("Index", "Records");
        }
        if (id == "BillingWorkflow.AcceptCompletion" && User.IsInRole("2"))
            return int.TryParse(Request.Query["repairRequestId"], out var completionRequest) && completionRequest > 0
                ? RedirectToAction("Detail", "Ledger", new { kind = "completions", id = completionRequest })
                : RedirectToAction("Index", "Ledger", new { kind = "completions" });
        if (id == "TechnicianInvitation.GetMyInvitations" && User.IsInRole("3"))
            return RedirectToAction("Invitations", "MyShops");
        if (id is "Review.CreateReview" or "Review.CreateReviewUpload")
        {
            if (!User.IsInRole("1")) return Forbid(WebAuthentication.Scheme);
            return RedirectToAction("Index", "Ledger", new { kind = "eligible" });
        }
        if (id == "Customer.CreateRepairRequestAsync")
        {
            if (!User.IsInRole("1")) return Forbid();
            return RedirectToAction("Index", "ShopWeb");
        }
        if (id is "Quote.AcceptQuote" or "Quote.RejectQuote")
            return RedirectToAction("Quotes", "Records");
        if (id is "CustomerRepairQuery.GetMyRepairRequests" or "Manager.GetRepairRequests" or "ShopRepairSearch.Search") return RedirectToAction("Index", "Records");
        if (id == "CustomerInvoiceLookup.GetInvoiceForRepair")
        {
            if (!User.IsInRole("1")) return Forbid(WebAuthentication.Scheme);
            int? requestIdForInvoice = int.TryParse(Request.Query["repairRequestId"], out var invoiceRequest)
                && invoiceRequest > 0 ? invoiceRequest : null;
            return RedirectToAction("Index", "Ledger", new { kind = "invoices", requestId = requestIdForInvoice });
        }
        if (id is "CustomerQuoteList.List" or "ManagerQuoteList.List") return RedirectToAction("Quotes", "Records", new { requestId = Request.Query["repairRequestId"].ToString() });
        if (id is "Quote.UpdateDraft" or "QuoteVersions.List") return int.TryParse(Request.Query["quoteId"],out var selectedQuote)&&selectedQuote>0?RedirectToAction("Index","V8",new{id=id=="Quote.UpdateDraft"?"quote-edit":"quote-versions",recordId=selectedQuote}):RedirectToAction("Quotes","Records");
        if (id is "Quote.GetQuote" or "Quote.SendQuote")
            return int.TryParse(Request.Query["quoteId"], out var quoteId) && quoteId > 0 ? RedirectToAction("QuoteDetail", "Records",new { id=quoteId }) : RedirectToAction("Quotes", "Records");
        if (id is "Manager.AcceptRepairRequest" or "Manager.RejectRepairRequest" or "Manager.AssignRepairTechnician" or "Manager.CreateManagerRepairSchedule" or "Quote.CreateQuote" or "TechnicianRepair.StartSurvey" or "TechnicianRepair.CompleteSurvey" or "TechnicianRepair.StartRepair" or "TechnicianRepair.RecordPartUsage" or "TechnicianRepair.CompleteRepair")
            if (!int.TryParse(Request.Query["repairRequestId"], out var requestId) || requestId <= 0) return RedirectToAction("Index", "Records");
        if (id.StartsWith("WarrantyPolicies.", StringComparison.Ordinal))
            return RedirectToAction("Policies", "WarrantyWeb", new { shopId = Request.Query["shopId"].ToString() });
        if (id == "WarrantyRequests.ListSchedules")
            return RedirectToAction("Index", "ScheduleWeb");
        if (id.StartsWith("Warranties.", StringComparison.Ordinal))
            return RedirectToAction("Index", "WarrantyWeb");
        if (id.StartsWith("WarrantyRequests.", StringComparison.Ordinal))
            return RedirectToAction("Requests", "WarrantyWeb");
        var operations = catalog.ForUser(User).Where(o => o.Id is not ("Customer.CreateRepairRequestAsync" or "Quote.AcceptQuote" or "Quote.RejectQuote")).ToArray();
        var operation = operations.FirstOrDefault(o => o.Id == id);
        if (operation is null) return NotFound();
        var section = WorkSections.Key(operation);
        if (section == "profile") return RedirectToAction(operation.Method == "GET" ? "Index" : "Edit", "Profile");
        if (section == "security") return RedirectToAction("Security", "Profile", new { id = operation.Id.Contains("Email") ? "email" : operation.Id.Contains("Phone") ? "phone" : "password" });
        if (section == "notifications") return RedirectToAction("Index", "Notifications");
        if (section == "chat") return RedirectToAction("Index", "Chat");
        ViewBag.Section = WorkSections.Build(operations).First(s => s.Key == section);
        ViewBag.Related = operations.Where(o => WorkSections.Key(o) == section && !WorkSections.IsAccount(section) && !WorkSections.IsDedicated(section)).ToArray();
        return View(operation);
    }
}
