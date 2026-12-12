using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Features.Quotes.DTOs;
using FixNear.Features.Quotes.Interfaces;
using FixNear.Features.Technicians.DTOs;
using FixNear.Features.Technicians.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "3")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class TechnicianWorkController(
    FixNearDbContext db,
    ITechnicianRepairService repairs,
    ITechnicianAssignmentService assignments,
    IQuoteService quotes) : Controller
{
    private int Uid => int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    private static readonly Dictionary<string, string> Titles = new()
    {
        ["survey"] = "Báo cáo khảo sát",
        ["quote"] = "Lập báo giá",
        ["start-survey"] = "Bắt đầu khảo sát",
        ["start-repair"] = "Bắt đầu sửa chữa",
        ["parts"] = "Ghi nhận linh kiện",
        ["complete"] = "Báo cáo hoàn thành sửa chữa",
        ["assignment"] = "Chi tiết công việc",
        ["accept"] = "Nhận công việc",
        ["reject"] = "Từ chối công việc"
    };

    [HttpGet]
    public async Task<IActionResult> Index(string operation, int repairRequestId = 0, int assignmentId = 0)
    {
        var model = await LoadAsync(operation, repairRequestId, assignmentId);
        return model is null ? NotFound() : View(model);
    }

    // Dữ liệu hiển thị luôn được truy vấn lại theo tài khoản đăng nhập.
    private async Task<TechnicianWorkPage?> LoadAsync(string operation, int requestId, int assignmentId)
    {
        if (operation is null || !Titles.TryGetValue(operation, out var title)) return null;
        var uid = Uid;
        var assignmentOperation = operation is "assignment" or "accept" or "reject";
        var query = db.RepairAssignment.AsNoTracking().Where(a => a.Technician.UserId == uid);
        query = assignmentOperation ? query.Where(a => a.RepairAssignmentId == assignmentId)
            : query.Where(a => a.RepairRequestId == requestId);
        var assignment = await query.OrderByDescending(a => a.RepairAssignmentId)
            .Select(a => new { a.RepairAssignmentId, a.RepairRequestId, a.TechnicianId, a.AssignmentStatus,
                a.RepairRequest.ShopId, Shop = a.RepairRequest.Shop.ShopName,
                Customer = a.RepairRequest.Customer.User.FullName, a.RepairRequest.Status,
                a.RepairRequest.Description, a.RejectionReason, Active = a.Technician.User.Status == 1 && a.Technician.TechnicianStatus == 1,
                Services = a.RepairRequest.RepairRequestService.Select(s => s.Service.ServiceName).ToList() })
            .FirstOrDefaultAsync();
        if (assignment is null || !assignment.Active) return null;
        requestId = assignment.RepairRequestId;
        var accepted = assignment.AssignmentStatus == (int)RepairAssignmentStatus.Accepted;
        var member = await db.TechnicianShop.AnyAsync(t => t.TechnicianId == assignment.TechnicianId &&
            t.ShopId == assignment.ShopId && t.Status == TechnicianShopStatus.Active && t.LeftAt == null);
        if (!assignmentOperation && !accepted) return null;
        var report = accepted ? await db.RepairReport.AsNoTracking()
            .Where(r => r.RepairRequestId == requestId && r.TechnicianId == assignment.TechnicianId)
            .OrderByDescending(r => r.RepairReportId).FirstOrDefaultAsync() : null;
        var status = (RepairRequestStatus)assignment.Status;
        // Đồng bộ điều kiện hiển thị nút với nghiệp vụ bắt đầu khảo sát.
        var surveyNow = DateTime.UtcNow;
        var canStartSurveyNow = await db.RepairSchedule.AnyAsync(s =>
            s.RepairRequestId == requestId &&
            s.TechnicianId == assignment.TechnicianId &&
            s.IsCurrent &&
            s.CancelledAt == null &&
            s.CustomerConfirmedAt != null &&
            (s.Status == (int)RepairScheduleStatus.Scheduled ||
             s.Status == (int)RepairScheduleStatus.Rescheduled) &&
            s.StartTime <= surveyNow && surveyNow < s.EndTime);
        var sent = await db.Quote.AnyAsync(q => q.RepairRequestId == requestId && q.Status != (int)QuoteStatus.Draft);
        var openQuote = (status is RepairRequestStatus.Inspecting or RepairRequestStatus.Quoted or RepairRequestStatus.Repairing) && await db.Quote.AnyAsync(q => q.RepairRequestId == requestId &&
            (status == RepairRequestStatus.Repairing
                ? q.IsSupplemental && (q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                      (!q.ValidUntil.HasValue || q.ValidUntil.Value > DateTime.UtcNow)
                    : !q.IsSupplemental && (q.Status == (int)QuoteStatus.Accepted ||
                        ((q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                         (!q.ValidUntil.HasValue || q.ValidUntil.Value > DateTime.UtcNow)))));
        var model = new TechnicianWorkPage
        {
            ShopId = assignment.ShopId, ObservedStatuses = await db.RepairRequestStatusHistory.AsNoTracking().Where(h => h.RepairRequestId == requestId).Select(h => h.NewStatus).Distinct().ToListAsync(),
            RequestId = requestId, AssignmentId = assignment.RepairAssignmentId, Operation = operation,
            Title = operation == "quote" && status == RepairRequestStatus.Repairing ? "Lập báo giá bổ sung" : operation == "quote" && status == RepairRequestStatus.Quoted ? "Lập báo giá mới" : title,
            Shop = assignment.Shop, Customer = assignment.Customer, Description = assignment.Description,
            Status = assignment.Status, AssignmentStatus = assignment.AssignmentStatus, Services = assignment.Services,
            HasSurvey = report != null, CanCreateQuote = accepted && member && report != null && !openQuote && (status is RepairRequestStatus.Inspecting or RepairRequestStatus.Quoted or RepairRequestStatus.Repairing), Diagnosis = report?.Diagnosis, Recommendation = report?.Recommendation,
            SurveyCreatedAt = report?.CreatedAt, SurveyUpdatedAt = report?.UpdatedAt,
            Result = report?.Result, WorkDescription = report?.WorkDescription, Reason = assignment.RejectionReason,
            CanSave = assignment.Active && member && (operation switch
            {
                "accept" or "reject" => assignment.AssignmentStatus == (int)RepairAssignmentStatus.Offered,
                "survey" => accepted && status == RepairRequestStatus.Inspecting && !sent,
                "quote" => accepted && report != null && !openQuote && (status is RepairRequestStatus.Inspecting or RepairRequestStatus.Quoted or RepairRequestStatus.Repairing),
                "start-survey" => accepted && canStartSurveyNow && status == RepairRequestStatus.Assigned,
                "start-repair" => accepted && status == RepairRequestStatus.QuoteApproved,
                "parts" or "complete" => accepted && status == RepairRequestStatus.Repairing,
                _ => false
            })
        };
        if (operation == "quote" && model.CanSave)
        {
            // Chỉ lấy giá hiện hành tại cửa hàng của yêu cầu; Service xác nhận lại khi lưu.
            var shopId = assignment.ShopId;
            var now = DateTime.UtcNow;
            model.Prices = await db.ServicePrice.AsNoTracking()
                .Where(p => p.ShopService.ShopId == shopId && p.ShopService.IsActive && p.ShopService.Service.IsActive &&
                    p.IsActive && p.EffectiveFrom <= now && (p.EffectiveTo == null || p.EffectiveTo > now))
                .Select(p => new TechnicianPriceChoice(1, p.ShopService.ServiceId, p.ShopService.Service.ServiceName, p.Price)).ToListAsync();
            model.Prices.AddRange(await db.ShopRepairItem.AsNoTracking().Where(p => p.ShopId == shopId && p.IsActive && p.RepairItem.IsActive)
                .Select(p => new TechnicianPriceChoice(2, p.RepairItemId, p.RepairItem.ItemName, p.Price)).ToListAsync());
            model.Prices.AddRange(await db.ShopRepairPart.AsNoTracking().Where(p => p.ShopId == shopId && p.IsActive && p.RepairPart.IsActive)
                .Select(p => new TechnicianPriceChoice(3, p.RepairPartId, p.RepairPart.PartName, p.Price)).ToListAsync());
            model.Prices = model.Prices.GroupBy(p => (p.Type, p.Id)).Select(g => g.First()).OrderBy(p => p.Name).ToList();
        }
        if (operation == "parts" && model.CanSave)
        {
            var approvedIds = db.Quote.Where(q => q.RepairRequestId == requestId && q.Status == (int)QuoteStatus.Accepted &&
                q.CustomerResponse == (int)QuoteCustomerResponse.Accepted).Select(q => q.QuoteId);
            var approved = await db.QuoteDetail.AsNoTracking().Where(d => approvedIds.Contains(d.QuoteId) &&
                d.ItemType == (int)QuoteItemType.RepairPart && d.RepairPartRefId.HasValue)
                .GroupBy(d => d.RepairPartRefId!.Value).Select(g => new { Id = g.Key, Quantity = g.Sum(d => d.Quantity) }).ToListAsync();
            var used = await db.RepairPartUsage.AsNoTracking().Where(u => u.RepairRequestId == requestId)
                .GroupBy(u => u.RepairPartId).Select(g => new { Id = g.Key, Quantity = g.Sum(u => u.Quantity) }).ToListAsync();
            var ids = approved.Select(p => p.Id).ToList();
            var parts = await db.RepairPart.AsNoTracking().Where(p => ids.Contains(p.RepairPartId) && p.IsActive)
                .Select(p => new { p.RepairPartId, p.PartName }).ToListAsync();
            model.Parts = parts.Select(p => new TechnicianPartChoice(p.RepairPartId, p.PartName,
                approved.Single(a => a.Id == p.RepairPartId).Quantity - (used.FirstOrDefault(u => u.Id == p.RepairPartId)?.Quantity ?? 0)))
                .Where(p => p.Remaining > 0).OrderBy(p => p.Name).ToList();
        }
        return model;
    }

    [HttpPost]
    public async Task<IActionResult> AssignmentResponse(int assignmentId, bool accept, string? reason)
    {
        var model = await LoadAsync(accept ? "accept" : "reject", 0, assignmentId);
        if (model is null) return NotFound();
        if (!model.CanSave)
        {
            TempData["AssignmentError"] = "Công việc không còn ở trạng thái chờ nhận hoặc bạn không còn quyền thao tác.";
            return RedirectToAction("Detail", "Records", new { id = model.RequestId });
        }
        try
        {
            if (!accept && (string.IsNullOrWhiteSpace(reason) || reason.Length > 500))
                throw new ArgumentException("Vui lòng nhập lý do từ chối (tối đa 500 ký tự).");
            if (accept) await assignments.AcceptAssignmentAsync(Uid, assignmentId);
            else await assignments.RejectAssignmentAsync(Uid, assignmentId, reason!);
            TempData["RecordMessage"] = accept ? "Đã nhận công việc. Bạn có thể tiếp tục theo lịch hẹn." : "Đã từ chối công việc.";
        }
        catch (UnauthorizedAccessException) { return Forbid(WebAuthentication.Scheme); }
        catch (KeyNotFoundException) { return NotFound(); }
        catch (Exception ex) when (ex is ArgumentException or InvalidOperationException)
        { TempData["AssignmentError"] = ex.Message; }
        return RedirectToAction("Detail", "Records", new { id = model.RequestId });
    }

    [HttpPost]
    public async Task<IActionResult> Save(TechnicianWorkInput input)
    {
        var model = await LoadAsync(input.Operation, input.RequestId, input.AssignmentId);
        if (model is null) return NotFound();
        if (!model.CanSave) return Forbid(WebAuthentication.Scheme);
        try
        {
            if (!ModelState.IsValid) throw new ArgumentException("Vui lòng kiểm tra các giá trị đã nhập.");
            switch (model.Operation)
            {
                case "survey":
                    var survey = new CreateSurveyReportDto { Diagnosis = input.Diagnosis ?? "", Recommendation = input.Recommendation };
                    if (model.HasSurvey) await repairs.UpdateSurveyAsync(Uid, model.RequestId, survey);
                    else await repairs.CompleteSurveyAsync(Uid, model.RequestId, survey);
                    TempData["TechnicianMessage"] = "Đã lưu báo cáo khảo sát.";
                    return RedirectToAction(nameof(Index), new { operation = "survey", repairRequestId = model.RequestId });
                case "quote":
                    var lines = input.Details ?? [];
                    if (lines.Count is < 1 or > 100 || lines.Any(d => d.Quantity <= 0 || d.Description?.Length > 500 ||
                        (d.ItemType == 1 ? d.Quantity != 1 || !d.ServiceRefId.HasValue || d.RepairItemRefId.HasValue || d.RepairPartRefId.HasValue :
                         d.ItemType == 2 ? !d.RepairItemRefId.HasValue || d.ServiceRefId.HasValue || d.RepairPartRefId.HasValue :
                         d.ItemType != 3 || !d.RepairPartRefId.HasValue || d.ServiceRefId.HasValue || d.RepairItemRefId.HasValue)))
                        throw new ArgumentException("Mỗi dòng chỉ chọn một mục; số lượng dịch vụ phải bằng 1.");
                    if (lines.GroupBy(d => (d.ItemType, d.ServiceRefId, d.RepairItemRefId, d.RepairPartRefId)).Any(g => g.Count() > 1))
                        throw new ArgumentException("Không chọn trùng mục báo giá; hãy điều chỉnh số lượng trên dòng hiện có.");
                    var quote = await quotes.CreateAsync(Uid, new CreateQuoteDto { RepairRequestId = model.RequestId, Details = lines,
                        ValidUntil = input.ValidUntil?.AddHours(-7) });
                    if (quote.Status != CreateQuoteStatus.Success || !quote.QuoteId.HasValue)
                        throw new InvalidOperationException("Không thể lập báo giá. Kiểm tra báo cáo khảo sát, giá hiện hành và báo giá đang chờ xử lý.");
                    return RedirectToAction("QuoteDetail", "Records", new { id = quote.QuoteId.Value });
                case "start-survey":
                    await repairs.StartSurveyAsync(Uid, model.RequestId);
                    return RedirectToAction(nameof(Index), new { operation = "survey", repairRequestId = model.RequestId });
                case "start-repair": await repairs.StartRepairAsync(Uid, model.RequestId); break;
                case "parts":
                    await repairs.RecordPartUsageAsync(Uid, model.RequestId, new CreateRepairPartUsageDto { RepairRequestId = model.RequestId,
                        RepairPartId = input.PartId, Quantity = input.Quantity, Note = input.Note }); break;
                case "complete":
                    await repairs.CompleteRepairAsync(Uid, model.RequestId, new CompleteRepairDto { Result = input.Result ?? "",
                        WorkDescription = input.WorkDescription, Recommendation = input.Recommendation }); break;
                case "accept": await assignments.AcceptAssignmentAsync(Uid, model.AssignmentId); break;
                case "reject": await assignments.RejectAssignmentAsync(Uid, model.AssignmentId, input.Reason ?? ""); break;
                default: return BadRequest();
            }
            TempData["RecordMessage"] = "Đã lưu thao tác thành công.";
            return RedirectToAction("Detail", "Records", new { id = model.RequestId });
        }
        catch (UnauthorizedAccessException) { return Forbid(WebAuthentication.Scheme); }
        catch (KeyNotFoundException) { return NotFound(); }
        catch (Exception ex) when (ex is ArgumentException or InvalidOperationException)
        {
            ModelState.AddModelError(string.Empty, ex.Message);
            model.Diagnosis = input.Diagnosis; model.Recommendation = input.Recommendation;
            model.Result = input.Result; model.WorkDescription = input.WorkDescription;
            model.Reason = input.Reason; model.PartId = input.PartId; model.Quantity = input.Quantity;
            model.Note = input.Note; model.ValidUntil = input.ValidUntil; model.Details = input.Details ?? [];
            return View("Index", model);
        }
    }
}
