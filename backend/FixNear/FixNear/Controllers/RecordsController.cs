using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.Quotes;
using FixNear.Features.Quotes.Interfaces;
using FixNear.Features.Quotes.DTOs;
using FixNear.Features.Repairs.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes=WebAuthentication.Scheme, Roles="1,2,3,4")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore=true, Location=ResponseCacheLocation.None)]
public class RecordsController(FixNearDbContext db, IQuoteService quotes, IRepairScheduleService schedules) : Controller
{
    private int Uid => int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
    private int Role => int.Parse(User.FindFirstValue(ClaimTypes.Role)!);
    private IQueryable<RepairRequest> RequestsQuery()
    {
        var uid=Uid; var q=db.RepairRequest.AsNoTracking();
        return Role switch {
            1=>q.Where(r=>r.Customer.UserId==uid),
            2=>q.Where(r=>db.ShopMember.Any(m=>m.ShopId==r.ShopId && r.CreatedAt>=m.JoinedAt && m.Manager.UserId==uid && m.Status==ShopMemberStatus.Active && m.LeftAt==null && (m.ShopRole==ShopRole.Owner || m.ShopRole==ShopRole.Manager))),
            3=>q.Where(r=>r.RepairAssignment.Any(a=>a.Technician.UserId==uid)),
            4=>q, _=>q.Where(r=>false)};
    }
    private IQueryable<Quote> QuotesQuery()
    {
        var uid=Uid; var q=db.Quote.AsNoTracking();
        return Role switch {1=>q.Where(x=>x.RepairRequest.Customer.UserId==uid && x.Status!=(int)QuoteStatus.Draft),2=>q.Where(x=>db.ShopMember.Any(m=>m.ShopId==x.RepairRequest.ShopId && x.CreatedAt>=m.JoinedAt && m.Manager.UserId==uid && m.Status==ShopMemberStatus.Active && m.LeftAt==null && (m.ShopRole==ShopRole.Owner || m.ShopRole==ShopRole.Manager))),3=>q.Where(x=>x.Technician.UserId==uid),4=>q,_=>q.Where(x=>false)};
    }
    [HttpGet] public async Task<IActionResult> Index(string? keyword, int? status, int page=1, int? shopId=null)
    {
        var q=RequestsQuery(); keyword=keyword?.Trim();
        if (shopId.HasValue && Role == 2) q = q.Where(r => r.ShopId == shopId.Value);
        if(!string.IsNullOrEmpty(keyword)) q=q.Where(r=>r.Shop.ShopName.Contains(keyword)|| (r.Description!=null && r.Description.Contains(keyword)) || r.RepairRequestService.Any(s=>s.Service.ServiceName.Contains(keyword)));
        if(status.HasValue) q=q.Where(r=>r.Status==status.Value);
        var total=await q.CountAsync(); var pages=Math.Max(1,(int)Math.Ceiling(total/15d)); page=Math.Clamp(page,1,pages);
        var rows=await q.OrderByDescending(r=>r.CreatedAt).ThenByDescending(r=>r.RepairRequestId).Skip((page-1)*15).Take(15).Select(r=>new RecordRow(r.RepairRequestId,r.RepairRequestId,r.Shop.ShopName,r.Description??"Yêu cầu sửa chữa",r.Status,r.CreatedAt,null)).ToListAsync();
        return View("Index",new RecordsPage(false,Role,keyword,status,null,page,pages,total,rows, ShopId: Role == 2 ? shopId : null));
    }
    [HttpGet] public async Task<IActionResult> Quotes(string? keyword,int? status,int? requestId,int page=1,bool history=false,int? shopId=null)
    {
        var q=QuotesQuery(); keyword=keyword?.Trim();
        if (shopId.HasValue && Role == 2) q = q.Where(x => x.RepairRequest.ShopId == shopId.Value);
        if(!string.IsNullOrEmpty(keyword)) q=q.Where(x=>x.QuoteNumber.Contains(keyword)||x.RepairRequest.Shop.ShopName.Contains(keyword));
        var now = DateTime.UtcNow;
        if(history) q=q.Where(x=>x.Status==(int)QuoteStatus.Accepted || x.Status==(int)QuoteStatus.Rejected ||
            ((x.Status == 1 || x.Status == 2) && x.ValidUntil.HasValue && x.ValidUntil.Value <= now));
        if(status == 5) q=q.Where(x=>(x.Status == 1 || x.Status == 2) && x.ValidUntil.HasValue && x.ValidUntil.Value <= now);
        else if(status.HasValue) q=q.Where(x=>x.Status==status.Value &&
            ((x.Status != 1 && x.Status != 2) || !x.ValidUntil.HasValue || x.ValidUntil.Value > now)); if(requestId.HasValue) q=q.Where(x=>x.RepairRequestId==requestId.Value);
        var total=await q.CountAsync(); var pages=Math.Max(1,(int)Math.Ceiling(total/15d)); page=Math.Clamp(page,1,pages);
        var rows=await q.OrderByDescending(x=>x.CreatedAt).ThenByDescending(x=>x.QuoteId).Skip((page-1)*15).Take(15).Select(x=>new RecordRow(x.QuoteId,x.RepairRequestId,x.RepairRequest.Shop.ShopName,x.QuoteNumber,(x.Status == 1 || x.Status == 2) && x.ValidUntil.HasValue && x.ValidUntil.Value <= now ? 5 : x.Status,x.CreatedAt,x.TotalAmount)).ToListAsync();
        return View("Index",new RecordsPage(true,Role,keyword,status,requestId,page,pages,total,rows,history,Role == 2 ? shopId : null));
    }
    [HttpGet] public async Task<IActionResult> Detail(int id)
    {
        var uid = Uid;
        var role = Role;

        // Giới hạn tài nguyên trước khi lấy địa chỉ, hình ảnh và lịch sử.
        var row = await RequestsQuery()
            .Where(r => r.RepairRequestId == id)
            .Select(r => new RequestDetail(
                r.RepairRequestId,
                r.ShopId,
                r.Shop.ShopName,
                r.Customer.User.FullName,
                r.Description,
                r.Status,
                r.RepairMethod,
                r.PreferredDate,
                r.PreferredTimeFrom,
                r.PreferredTimeTo,
                r.CreatedAt,
                r.RepairRequestService.Select(s => s.Service.ServiceName).ToList(),
                r.RepairAssignment
                    .Where(a => role == 2 || role == 4 || a.Technician.UserId == uid)
                    .OrderByDescending(a => a.AssignedAt)
                    .Select(a => new RequestAssignment(a.RepairAssignmentId, a.TechnicianId,
                        a.Technician.User.FullName, a.AssignmentStatus)).ToList(),
                r.RepairRequestStatusHistory.OrderByDescending(h => h.CreatedAt)
                    .Select(h => new RequestHistory(h.NewStatus, h.Reason, h.CreatedAt)).ToList(),
                r.RepairSchedule
                    .Where(s => s.IsCurrent && (role != 3 || (s.Technician.UserId == uid && s.CustomerConfirmedAt != null)))
                    .OrderBy(s => s.StartTime)
                    .Select(s => new RequestSchedule(s.RepairScheduleId, s.StartTime, s.EndTime,
                        s.Technician.User.FullName, s.Status, s.CustomerConfirmedAt, s.CancelReason)).ToList(),
                r.RepairMethod == 1
                    ? (r.Address != null && (role != 3 || r.RepairAssignment.Any(a => a.Technician.UserId == uid && a.AssignmentStatus == 2)) ? r.Address.AddressLine + ", " + r.Address.Ward.WardName + ", " + r.Address.Province.ProvinceName : null)
                    : r.Shop.Address.AddressLine + ", " + r.Shop.Address.Ward.WardName + ", " + r.Shop.Address.Province.ProvinceName,
                r.RepairRequestImage.OrderBy(i => i.DisplayOrder)
                    .Select(i => new RequestImage(i.ImageUrl, i.Caption)).ToList(),
                r.RepairSchedule
                    .Where(s => !s.IsCurrent && (role != 3 || (s.Technician.UserId == uid && s.CustomerConfirmedAt != null)))
                    .OrderByDescending(s => s.StartTime)
                    .Select(s => new RequestSchedule(s.RepairScheduleId, s.StartTime, s.EndTime,
                        s.Technician.User.FullName, s.Status, s.CustomerConfirmedAt, s.CancelReason)).ToList()))
            .FirstOrDefaultAsync();

        if (row == null) return NotFound();
        ViewBag.Role = role;
        if (row.Status == (int)RepairRequestStatus.Paid && role is 1 or 2)
        {
            ViewBag.WarrantyCount = await db.Warranty.CountAsync(w => w.RepairRequestId == id);
            ViewBag.CoveredLineCount = await db.QuoteDetail.CountAsync(d => d.Quote.RepairRequestId == id && d.Quote.Status == (int)QuoteStatus.Accepted && d.Quote.CustomerResponse == (int)QuoteCustomerResponse.Accepted && d.WarrantyDays > 0);
            if (role == 1)
            {
                var reviewed = await db.Review.Where(v => v.RepairRequestId == id).Select(v => v.ReviewType).ToListAsync();
                ViewBag.CanReviewPaid = await db.RepairRequest.AnyAsync(r => r.RepairRequestId == id && r.CompletedAt != null) && await db.Invoice.AnyAsync(i => i.RepairRequestId == id && i.PaidAt != null) && (!reviewed.Contains(1) || (!reviewed.Contains(2) && await db.RepairAssignment.AnyAsync(a => a.RepairRequestId == id && a.AssignmentStatus == 2)));
            }
        }
        if (role is 1 or 2 or 3)
        {
            var actionableQuote = await QuotesQuery().Where(q => q.RepairRequestId == id &&
                (q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                (!q.ValidUntil.HasValue || q.ValidUntil.Value > DateTime.UtcNow))
                .OrderByDescending(q => q.QuoteId).Select(q => new { q.QuoteId, q.Status, q.ValidUntil }).FirstOrDefaultAsync();
            ViewBag.NextQuoteId = actionableQuote?.QuoteId;
            ViewBag.NextQuoteStatus = actionableQuote?.Status;
            ViewBag.NextQuoteExpired = actionableQuote?.ValidUntil is DateTime until && until <= DateTime.UtcNow;
            ViewBag.ScheduleExists = await db.RepairSchedule.AnyAsync(s => s.RepairRequestId == id);
            if ((role is 1 or 2) && row.Status == (int)RepairRequestStatus.Completed)
            {
                var invoice = db.Invoice.AsNoTracking().Where(i => i.RepairRequestId == id);
                if (role == 2) invoice = invoice.Where(i => db.ShopMember.Any(m => m.ShopId == i.ShopId && m.Manager.UserId == uid && m.Status == ShopMemberStatus.Active && m.LeftAt == null && (m.ShopRole == ShopRole.Owner || m.ShopRole == ShopRole.Manager) && i.IssuedAt >= m.JoinedAt));
                var invoiceId = await invoice.Select(i => (int?)i.InvoiceId).FirstOrDefaultAsync();
                ViewBag.NextInvoiceId = invoiceId;
                if (invoiceId.HasValue)
                    ViewBag.NextPaymentId = await db.Payment.Where(x => x.InvoiceId == invoiceId.Value && x.Status == 1).OrderByDescending(x => x.PaymentId).Select(x => (int?)x.PaymentId).FirstOrDefaultAsync();
            }
        }
        if (role == 2 && row.Status == (int)RepairRequestStatus.Completed)
            ViewBag.ManagerAccepted = await RequestsQuery().AnyAsync(r => r.RepairRequestId == id && r.ManagerAcceptedAt != null);
        if (role == 3)
        {
            ViewBag.HasPendingSchedule = await db.RepairSchedule.AnyAsync(s => s.RepairRequestId == id && s.IsCurrent && s.CancelledAt == null && s.CustomerConfirmedAt == null && s.Technician.UserId == uid);
            ViewBag.HasSurvey = await db.RepairReport.AnyAsync(r => r.RepairRequestId == id &&
                r.Technician.UserId == uid && r.Diagnosis != null);
            ViewBag.HasOpenQuote = await db.Quote.AnyAsync(q => q.RepairRequestId == id &&
                (row.Status == (int)RepairRequestStatus.Repairing
                    ? q.IsSupplemental && (q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                      (!q.ValidUntil.HasValue || q.ValidUntil.Value > DateTime.UtcNow)
                    : !q.IsSupplemental && (q.Status == (int)QuoteStatus.Accepted ||
                        ((q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                         (!q.ValidUntil.HasValue || q.ValidUntil.Value > DateTime.UtcNow)))));
        }
        return View(row);
    }
    [HttpGet]
    public async Task<IActionResult> QuoteDetail(int id)
    {
        var scope = await QuotesQuery().Where(q => q.QuoteId == id)
            .Select(q => new { q.RepairRequest.ShopId, q.RepairRequest.Shop.ShopName, q.RepairRequestId, q.IsSupplemental })
            .FirstOrDefaultAsync();
        if (scope is null) return NotFound();

        ViewBag.SupersededQuote = await db.Quote.AnyAsync(q => q.RepairRequestId == scope.RepairRequestId && q.IsSupplemental == scope.IsSupplemental && q.QuoteId > id);

        // Admin giám sát báo giá ở chế độ chỉ đọc; không mở thêm quyền trên API Mobile.
        var quote = Role == 4
            ? await QuotesQuery().Where(q => q.QuoteId == id).Select(q => new QuoteResponseDto
            {
                QuoteId = q.QuoteId,
                RepairRequestId = q.RepairRequestId,
                QuoteNumber = q.QuoteNumber,
                TotalAmount = q.TotalAmount,
                TravelFee = q.IsSupplemental ? 0m : q.RepairRequest.TravelFee,
                PlatformFee = q.IsSupplemental ? 0m : q.RepairRequest.PlatformFee,
                Status = q.Status,
                IsSupplemental = q.IsSupplemental,
                ValidUntil = q.ValidUntil,
                CreatedAt = q.CreatedAt,
                Details = q.QuoteDetail.OrderBy(d => d.QuoteDetailId).Select(d => new QuoteDetailResponseDto
                {
                    QuoteDetailId = d.QuoteDetailId,
                    ItemType = d.ItemType,
                    ServiceRefId = d.ServiceRefId,
                    RepairItemRefId = d.RepairItemRefId,
                    RepairPartRefId = d.RepairPartRefId,
                    Description = d.Description,
                    Quantity = d.Quantity,
                    UnitPrice = d.UnitPrice,
                    Amount = d.Amount,
                    WarrantyDays = d.WarrantyDays,
                    WarrantyTerms = d.WarrantyTerms
                }).ToList(),
                History = q.QuoteHistory.OrderBy(h => h.CreatedAt).Select(h => new QuoteHistoryResponseDto
                {
                    OldStatus = h.OldStatus,
                    NewStatus = h.NewStatus,
                    ChangeNote = h.ChangeNote,
                    CreatedAt = h.CreatedAt
                }).ToList()
            }).FirstOrDefaultAsync()
            : await quotes.GetByIdAsync(id, Uid, Role);
        if (quote is null) return NotFound();
        var lines = await BuildQuotePresentationAsync(id, scope.ShopId,
            quote.Status == (int)QuoteStatus.Draft);
        return View(new QuotePage(quote, Role, scope.ShopName, scope.ShopId, lines));
    }

    // Dùng chung dữ liệu hiển thị cho chi tiết, chỉnh sửa và lịch sử phiên bản.
    // Chỉ đọc sau khi xác định phạm vi truy cập của người đăng nhập.
    [HttpGet]
    public async Task<IActionResult> QuotePresentation(int id)
    {
        var scope = await QuotesQuery().Where(q => q.QuoteId == id)
            .Select(q => new { q.RepairRequest.ShopId, q.Status })
            .FirstOrDefaultAsync();
        if (scope is null) return NotFound();

        var isDraft = scope.Status == (int)QuoteStatus.Draft;
        var lines = await BuildQuotePresentationAsync(id, scope.ShopId, isDraft);
        return Json(new { isDraft, lines });
    }

    private async Task<List<QuoteLinePresentation>> BuildQuotePresentationAsync(
        int quoteId, int shopId, bool isDraft)
    {
        var lines = await db.QuoteDetail.AsNoTracking()
            .Where(d => d.QuoteId == quoteId)
            .OrderBy(d => d.QuoteDetailId)
            .Select(d => new
            {
                d.QuoteDetailId,
                d.ItemType,
                d.ServiceRefId,
                d.RepairItemRefId,
                d.RepairPartRefId,
                Name = d.ServiceRef != null ? d.ServiceRef.ServiceName
                    : d.RepairItemRef != null ? d.RepairItemRef.ItemName
                    : d.RepairPartRef != null ? d.RepairPartRef.PartName : null,
                d.WarrantyDays,
                d.WarrantyTerms
            }).ToListAsync();

        // Bản nháp đọc đúng chính sách theo cửa hàng + loại mục + ID danh mục chung.
        // Báo giá đã gửi chỉ đọc cam kết đã chốt, không dùng chính sách hiện hành.
        var policies = new Dictionary<(int Kind, int CatalogId), (int Days, string? Terms)>();
        if (isDraft)
        {
            var services = await db.ShopService.AsNoTracking().Where(x => x.ShopId == shopId)
                .Select(x => new { Id = x.ServiceId, x.WarrantyDays, x.WarrantyTerms }).ToListAsync();
            var items = await db.ShopRepairItem.AsNoTracking().Where(x => x.ShopId == shopId)
                .Select(x => new { Id = x.RepairItemId, x.WarrantyDays, x.WarrantyTerms }).ToListAsync();
            var parts = await db.ShopRepairPart.AsNoTracking().Where(x => x.ShopId == shopId)
                .Select(x => new { Id = x.RepairPartId, x.WarrantyDays, x.WarrantyTerms }).ToListAsync();
            foreach (var x in services) policies[(1, x.Id)] = (x.WarrantyDays, x.WarrantyTerms);
            foreach (var x in items) policies[(2, x.Id)] = (x.WarrantyDays, x.WarrantyTerms);
            foreach (var x in parts) policies[(3, x.Id)] = (x.WarrantyDays, x.WarrantyTerms);
        }

        return lines.Select(d =>
        {
            var catalogId = d.ItemType switch
            {
                1 => d.ServiceRefId,
                2 => d.RepairItemRefId,
                3 => d.RepairPartRefId,
                _ => null
            };
            int? days = d.WarrantyDays;
            var terms = d.WarrantyTerms;
            if (isDraft)
            {
                var found = policies.TryGetValue((d.ItemType, catalogId ?? 0), out var policy);
                days = found ? policy.Days : null;
                terms = found ? policy.Terms : null;
            }
            return new QuoteLinePresentation(d.QuoteDetailId, d.ItemType, catalogId,
                d.Name ?? "Tên hạng mục không còn khả dụng", days, terms);
        }).ToList();
    }

    // Gửi ngay từ chi tiết báo giá. Service giữ nguyên kiểm tra quyền, transaction,
    // chốt bảo hành, lưu phiên bản và gửi thông báo cho khách hàng.
    [HttpPost, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2")]
    public async Task<IActionResult> SendQuote(int id)
    {
        if (!await QuotesQuery().AnyAsync(q => q.QuoteId == id)) return NotFound();
        var result = await quotes.SendAsync(id, Uid);
        if (result == SendQuoteResult.NotFound) return NotFound();
        if (result == SendQuoteResult.Success)
            TempData["RecordMessage"] = "Đã gửi báo giá cho khách hàng. Đang chờ khách hàng phản hồi.";
        else
            TempData["RecordError"] = "Không thể gửi báo giá. Báo giá có thể đã hết hiệu lực, đã gửi hoặc công việc không còn ở trạng thái cho phép.";
        return RedirectToAction(nameof(QuoteDetail), new { id });
    }

    [HttpPost, Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1")]
    public async Task<IActionResult> Respond(int id,bool accept)
    {
        var outcome=accept?(await quotes.AcceptQuoteAsync(id,Uid)).ToString():(await quotes.RejectQuoteAsync(id,Uid)).ToString();
        if (outcome == "Success")
            TempData["RecordMessage"] = "Đã ghi nhận phản hồi báo giá.";
        else
            TempData["RecordError"] = "Không thể phản hồi báo giá. Báo giá có thể đã hết hạn hoặc không còn chờ phản hồi.";
        return RedirectToAction(nameof(QuoteDetail),new{id});
    }
    // Web và Mobile dùng chung nghiệp vụ xác nhận, không thao tác trực tiếp bảng lịch.
    [HttpPost, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1")]
    public async Task<IActionResult> RespondSchedule(int id, int scheduleId, bool accept, string? reason)
    {
        try
        {
            var result = await schedules.RespondAsync(Uid, id, scheduleId, accept, reason, HttpContext.RequestAborted);
            if (result.StatusCode == 404) return NotFound();
            if (result.StatusCode >= 400) TempData["RecordError"] = result.Message;
        }
        catch (DbUpdateException)
        {
            TempData["RecordError"] = "Lịch đã thay đổi hoặc trùng khung giờ. Vui lòng tải lại.";
        }
        return RedirectToAction(nameof(Detail), new { id });
    }

    [HttpPost, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2")]
    public async Task<IActionResult> CancelSchedule(int id, int shopId, int scheduleId, string reason)
    {
        try
        {
            var result = await schedules.CancelAsync(Uid, shopId, scheduleId, reason, HttpContext.RequestAborted);
            if (result.StatusCode == 404) return NotFound();
            if (result.StatusCode >= 400) TempData["RecordError"] = result.Message;
        }
        catch (DbUpdateException)
        {
            TempData["RecordError"] = "Lịch đã thay đổi. Vui lòng tải lại.";
        }
        return RedirectToAction(nameof(Detail), new { id });
    }
}
