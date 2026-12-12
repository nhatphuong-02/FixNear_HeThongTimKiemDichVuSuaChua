using System.Security.Claims;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.Security;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.Billing;
using FixNear.Domain.Models.Reviews;
using FixNear.Features.Invoices.DTOs;
using FixNear.Features.Invoices.Interfaces;
using FixNear.Features.Payments.DTOs;
using FixNear.Features.Payments.Interfaces;
using FixNear.Features.Reviews.DTOs;
using FixNear.Features.Reviews.Interfaces;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Http;
using Microsoft.EntityFrameworkCore;
namespace FixNear.Controllers;

[Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1,2,3,4")]
[AutoValidateAntiforgeryToken]
[ResponseCache(NoStore=true,Location=ResponseCacheLocation.None)]
public sealed class LedgerController(FixNearDbContext db,IInvoiceService invoices,IPaymentService payments,IReviewService reviews):Controller
{
    private int Uid=>int.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)!);
    private int Role=>int.Parse(User.FindFirstValue(ClaimTypes.Role)!);
    private IQueryable<RepairRequest> Repairs(){var uid=Uid;var q=db.RepairRequest.AsNoTracking();return Role switch{
        1=>q.Where(r=>r.Customer.UserId==uid),
        2=>q.Where(r=>db.ShopMember.Any(m=>m.ShopId==r.ShopId&&m.Manager.UserId==uid&&m.Manager.User.Status==1&&m.Status==ShopMemberStatus.Active&&m.LeftAt==null&&(m.ShopRole==ShopRole.Owner||m.ShopRole==ShopRole.Manager)&&r.CreatedAt>=m.JoinedAt)),
        3=>q.Where(r=>r.RepairAssignment.Any(a=>a.Technician.UserId==uid&&a.AssignmentStatus==2)),4=>q,_=>q.Where(r=>false)};}
    private IQueryable<Invoice> Invoices(){var ids=Repairs().Select(r=>r.RepairRequestId);var q=db.Invoice.AsNoTracking().Where(i=>ids.Contains(i.RepairRequestId)); if(Role==2){var uid=Uid;var membership=Access.Shops(db,uid);q=q.Where(i=>membership.Any(m=>m.ShopId==i.ShopId&&i.IssuedAt>=m.JoinedAt));}return q;}
    private IQueryable<Payment> Payments(){var ids=Invoices().Select(i=>i.InvoiceId);return db.Payment.AsNoTracking().Where(p=>ids.Contains(p.InvoiceId));}
    private IQueryable<Review> Reviews(){var uid=Uid;var q=db.Review.AsNoTracking();var ids=Repairs().Select(r=>r.RepairRequestId);return Role switch{1=>q.Where(r=>r.Customer.UserId==uid),2=>q.Where(r=>r.ReviewType==1&&ids.Contains(r.RepairRequestId)),3=>q.Where(r=>r.ReviewType==2&&r.Technician!=null&&r.Technician.UserId==uid),4=>q,_=>q.Where(r=>false)};}
    private IQueryable<RepairRequest> Eligible()=>Repairs().Where(r=>r.CompletedAt!=null&&db.Invoice.Any(i=>i.RepairRequestId==r.RepairRequestId&&i.PaidAt!=null)&&(!db.Review.Any(v=>v.RepairRequestId==r.RepairRequestId&&v.ReviewType==1)||(!db.Review.Any(v=>v.RepairRequestId==r.RepairRequestId&&v.ReviewType==2)&&r.RepairAssignment.Any(a=>a.AssignmentStatus==2))));
    private IQueryable<RepairRequest> Completions()=>Repairs().Where(r=>r.CompletedAt!=null||r.ManagerAcceptedAt!=null||r.Status==9||r.Status==10);
    private static string InvoiceStatus(int x)=>x switch{1=>"Chưa thanh toán",2=>"Đã thanh toán",3=>"Đã hủy",_=>"Trạng thái khác"};
    private static string PaymentStatus(int x)=>x switch{1=>"Chờ xác nhận",2=>"Thành công",3=>"Thất bại",_=>"Trạng thái khác"};
    private static string Method(int x)=>x switch{1=>"Tiền mặt",3=>"Chuyển khoản",_=>"Phương thức khác"};
    private static string Title(string kind,int role)=>kind switch{"invoices"=>role==1?"Hóa đơn của tôi":"Tất cả hóa đơn","payments"=>role==1?"Thanh toán của tôi":"Tất cả thanh toán","completions"=>"Nghiệm thu sửa chữa","reviews"=>role==1?"Đánh giá của tôi":"Đánh giá","eligible"=>"Dịch vụ đã sử dụng chưa đánh giá",_=>""};
    [HttpGet] public async Task<IActionResult> Index(string kind="invoices",string? keyword=null,string? status=null,int? requestId=null,int page=1)
    {
        if(Title(kind,Role)==""||kind=="eligible"&&Role!=1)return NotFound(); keyword=keyword?.Trim();if(keyword?.Length>100)return BadRequest();
        IQueryable<LedgerRow> q;
        string[] states;
        // SQL projections use translatable expressions rather than presentation helpers.
        switch(kind){
        case "invoices":states=["Chưa thanh toán","Đã thanh toán","Đã hủy","Trạng thái khác"];q=Invoices().Select(i=>new LedgerRow{Id=i.InvoiceId,RequestId=i.RepairRequestId,Shop=i.Shop.ShopName,Title=i.InvoiceNumber,Summary=i.RepairRequest.Description??"Sửa chữa",Status=i.Status==1?"Chưa thanh toán":i.Status==2?"Đã thanh toán":i.Status==3?"Đã hủy":"Trạng thái khác",Created=i.IssuedAt,Amount=i.TotalAmount});break;
        case "payments":states=["Chờ xác nhận","Thành công","Thất bại","Trạng thái khác"];q=Payments().Select(p=>new LedgerRow{Id=p.PaymentId,RequestId=p.Invoice.RepairRequestId,Shop=p.Invoice.Shop.ShopName,Title=p.Invoice.InvoiceNumber,Summary=p.PaymentMethod==1?"Tiền mặt":p.PaymentMethod==3?"Chuyển khoản":"Phương thức khác",Status=p.Status==1?"Chờ xác nhận":p.Status==2?"Thành công":p.Status==3?"Thất bại":"Trạng thái khác",Created=p.CreatedAt,Amount=p.Amount});break;
        case "reviews":states=[];q=Reviews().Select(r=>new LedgerRow{Id=r.ReviewId,RequestId=r.RepairRequestId,Shop=r.Shop.ShopName,Title=r.ReviewType==1?"Đánh giá cửa hàng":r.Technician!=null?r.Technician.User.FullName:"Đánh giá kỹ thuật viên",Summary=r.Comment??"Không có bình luận",Status=r.Rating==5?"5 sao":r.Rating==4?"4 sao":r.Rating==3?"3 sao":r.Rating==2?"2 sao":"1 sao",Created=r.CreatedAt,Amount=null});states=["5 sao","4 sao","3 sao","2 sao","1 sao"];break;
        case "eligible":states=[];q=Eligible().Select(r=>new LedgerRow{Id=r.RepairRequestId,RequestId=r.RepairRequestId,Shop=r.Shop.ShopName,Title="Dịch vụ đã sử dụng",Summary=r.Description??"Sửa chữa",Status="Có thể đánh giá",Created=r.CompletedAt??r.CreatedAt,Amount=null});break;
        default:states=["Chờ nghiệm thu","Đã nghiệm thu"];q=Completions().Select(r=>new LedgerRow{Id=r.RepairRequestId,RequestId=r.RepairRequestId,Shop=r.Shop.ShopName,Title="Kết quả sửa chữa",Summary=r.Description??"Sửa chữa",Status=r.ManagerAcceptedAt==null?"Chờ nghiệm thu":"Đã nghiệm thu",Created=r.CompletedAt??r.CreatedAt,Amount=null});break;
        }
        if(requestId.HasValue)q=q.Where(r=>r.RequestId==requestId.Value);
        if(!string.IsNullOrEmpty(keyword))q=q.Where(r=>r.Shop.Contains(keyword)||r.Title.Contains(keyword)||r.Summary.Contains(keyword)||db.RepairRequestService.Any(s=>s.RepairRequestId==r.RequestId&&s.Service.ServiceName.Contains(keyword)));
        if(!string.IsNullOrEmpty(status))q=q.Where(r=>r.Status==status);
        int total=await q.CountAsync(),pages=Math.Max(1,(int)Math.Ceiling(total/15d));page=Math.Clamp(page,1,pages);
        var rows=await q.OrderByDescending(r=>r.Created).ThenByDescending(r=>r.Id).Skip((page-1)*15).Take(15).ToListAsync();
        var requestIds=rows.Select(r=>r.RequestId).Distinct().ToArray();
        var serviceRows=await db.RepairRequestService.AsNoTracking().Where(s=>requestIds.Contains(s.RepairRequestId)).Select(s=>new {s.RepairRequestId,s.Service.ServiceName}).ToListAsync();
        var names=serviceRows.GroupBy(s=>s.RepairRequestId).ToDictionary(g=>g.Key,g=>string.Join(", ",g.Select(x=>x.ServiceName).Distinct()));
        rows=rows.Select(r=>r with {Services=names.GetValueOrDefault(r.RequestId,"")}).ToList();
        return View(new LedgerPage(kind,Title(kind,Role),Role,keyword,status,requestId,page,pages,total,rows,states));
    }
    [HttpGet] public async Task<IActionResult> Detail(string kind,int id)
    {
        LedgerDetail model;
        switch(kind){
        case "invoices":{
            var i=await Invoices().Include(x=>x.Shop).Include(x=>x.InvoiceDetail).Include(x=>x.Payment).Include(x=>x.RepairRequest).FirstOrDefaultAsync(x=>x.InvoiceId==id);if(i==null)return NotFound();
            model=new(kind,new(i.InvoiceId,i.RepairRequestId,i.Shop.ShopName,i.InvoiceNumber,i.RepairRequest.Description??"Sửa chữa",InvoiceStatus(i.Status),i.IssuedAt,i.TotalAmount),Role){Lines=i.InvoiceDetail.Select(d=>new LedgerLine(d.Description,d.Quantity,d.UnitPrice,d.Amount)).ToList(),Notes=[new("Phí di chuyển",i.TravelFee.ToString("N0", System.Globalization.CultureInfo.GetCultureInfo("vi-VN"))+" đ"),new("Phí nền tảng",i.PlatformFee.ToString("N0", System.Globalization.CultureInfo.GetCultureInfo("vi-VN"))+" đ"),new("Ngày thanh toán",i.PaidAt.HasValue?"Đã thanh toán":"Chưa thanh toán",i.PaidAt)],Related=i.Payment.Select(p=>new LedgerRow(p.PaymentId,i.RepairRequestId,i.Shop.ShopName,Method(p.PaymentMethod),"",PaymentStatus(p.Status),p.CreatedAt,p.Amount)).ToList(),CanPay=Role==1&&i.Status==1&&i.PaidAt==null&&i.Payment.Count==0&&i.TotalAmount>0,CanTransfer=(Role==1||Role==2)&&i.PaidAt==null&&i.Payment.Any(p=>p.PaymentMethod==3&&p.Status==1),InvoiceId=id};break;}
        case "payments":{
            var p=await Payments().Include(x=>x.Invoice).ThenInclude(i=>i.Shop).Include(x=>x.PaymentTransaction).FirstOrDefaultAsync(x=>x.PaymentId==id);if(p==null)return NotFound();
            model=new(kind,new(p.PaymentId,p.Invoice.RepairRequestId,p.Invoice.Shop.ShopName,p.Invoice.InvoiceNumber,Method(p.PaymentMethod),PaymentStatus(p.Status),p.CreatedAt,p.Amount),Role){InvoiceId=p.InvoiceId,Notes=p.PaymentTransaction.OrderByDescending(t=>t.CreatedAt).Select(t=>new LedgerNote("Cập nhật thanh toán",PaymentStatus(t.Status),t.CreatedAt)).ToList(),CanTransfer=(Role==1||Role==2)&&p.PaymentMethod==3&&p.Status==1&&p.Invoice.PaidAt==null,CanConfirm=Role==2&&p.PaymentMethod==3&&p.Status==1&&p.Invoice.PaidAt==null};break;}
        case "completions":{
            var r=await Completions().Include(x=>x.Shop).Include(x=>x.RepairReport).ThenInclude(x=>x.Technician).ThenInclude(x=>x.User).Include(x=>x.RepairRequestService).ThenInclude(x=>x.Service).FirstOrDefaultAsync(x=>x.RepairRequestId==id);if(r==null)return NotFound();
            var quote=await db.Quote.AsNoTracking().Where(q=>q.RepairRequestId==id&&!q.IsSupplemental&&q.Status==(int)QuoteStatus.Accepted).Select(q=>(int?)q.QuoteId).FirstOrDefaultAsync();
            ViewBag.BankReady = !string.IsNullOrWhiteSpace(r.Shop.BankBin) && !string.IsNullOrWhiteSpace(r.Shop.BankAccountNo) && !string.IsNullOrWhiteSpace(r.Shop.BankAccountName);
            ViewBag.CanSetBank = Role == 2 && await db.ShopMember.AnyAsync(m => m.ShopId == r.ShopId && m.Manager.UserId == Uid && m.Manager.IsPartner && m.ShopRole == ShopRole.Owner && m.LeftAt == null && m.Status == ShopMemberStatus.Active);
            var invoice=await Invoices().Where(i=>i.RepairRequestId==id).Select(i=>(int?)i.InvoiceId).FirstOrDefaultAsync();
            bool pending=await db.Quote.AnyAsync(q=>q.RepairRequestId==id&&q.IsSupplemental&&(q.Status==(int)QuoteStatus.Draft||q.Status==(int)QuoteStatus.Sent));
            var notes=new List<LedgerNote>{new("Hoàn thành sửa chữa",r.CompletedAt.HasValue?"Đã hoàn thành":"Chưa xác nhận",r.CompletedAt),new("Nghiệm thu",r.ManagerAcceptedAt.HasValue?"Đã nghiệm thu":"Chờ cửa hàng nghiệm thu",r.ManagerAcceptedAt)};
            notes.AddRange(r.RepairReport.Where(t=>Role!=3||t.Technician.UserId==Uid).SelectMany(t=>new[]{new LedgerNote("Kỹ thuật viên: "+t.Technician.User.FullName,t.WorkDescription,t.CreatedAt),new LedgerNote("Chẩn đoán",t.Diagnosis),new LedgerNote("Kết quả",t.Result),new LedgerNote("Khuyến nghị",t.Recommendation)}));
            model=new(kind,new(id,id,r.Shop.ShopName,"Kết quả sửa chữa",string.Join(", ",r.RepairRequestService.Select(s=>s.Service.ServiceName)),r.ManagerAcceptedAt.HasValue?"Đã nghiệm thu":"Chờ nghiệm thu",r.CompletedAt??r.CreatedAt),Role){ShopId=r.ShopId,InvoiceId=invoice,QuoteId=quote,Notes=notes,CanAccept=Role==2&&r.Status==9&&r.ManagerAcceptedAt==null&&!pending,CanIssue=Role==2&&r.Status==9&&r.ManagerAcceptedAt!=null&&invoice==null&&quote!=null&&!pending};break;}
        case "reviews":{
            var v=await Reviews().Include(x=>x.Shop).Include(x=>x.Technician).ThenInclude(x=>x!.User).Include(x=>x.ReviewReply).Include(x=>x.RepairRequest).ThenInclude(x=>x.RepairRequestService).ThenInclude(x=>x.Service).FirstOrDefaultAsync(x=>x.ReviewId==id);if(v==null)return NotFound();
            model=new(kind,new(id,v.RepairRequestId,v.Shop.ShopName,v.ReviewType==1?"Đánh giá cửa hàng":v.Technician?.User.FullName??"Đánh giá kỹ thuật viên",string.Join(", ",v.RepairRequest.RepairRequestService.Select(s=>s.Service.ServiceName)),v.Rating+" sao",v.CreatedAt),Role){Notes=new[]{new LedgerNote("Nội dung đánh giá",v.Comment??"Không có bình luận",v.CreatedAt)}.Concat(v.ReviewReply.Select(r=>new LedgerNote("Phản hồi cửa hàng",r.ReplyContent,r.CreatedAt))).ToList(),ImageUrls=(await db.ReviewImage.AsNoTracking().Where(x=>x.ReviewId==id).OrderBy(x=>x.DisplayOrder).Select(x=>x.ImageUrl).ToListAsync()).Where(IsDisplayableReviewImage).ToList(),CanReply=Role==2&&v.ReviewType==1&&v.ReviewReply.Count==0};break;}
        default:return NotFound();}
        return View(model);
    }
    [HttpPost,Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1")]
    public async Task<IActionResult> Pay(int id,int method){if(!await Invoices().AnyAsync(i=>i.InvoiceId==id))return NotFound();var res=await payments.CreateAsync(new CreatePaymentDto{InvoiceId=id,PaymentMethod=method},Uid);TempData["LedgerMessage"]=res.Status==CreatePaymentStatus.Success?"Đã tạo yêu cầu thanh toán.":"Không thể tạo thanh toán. Kiểm tra trạng thái hóa đơn hoặc yêu cầu thanh toán đã tồn tại.";return res.Status==CreatePaymentStatus.Success?RedirectToAction(nameof(Detail),new{kind="payments",id=res.PaymentId}):RedirectToAction(nameof(Detail),new{kind="invoices",id});}
    [HttpPost,Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="2")]
    public async Task<IActionResult> Issue(int id){if(!await Completions().AnyAsync(r=>r.RepairRequestId==id))return NotFound();var quote=await db.Quote.Where(q=>q.RepairRequestId==id&&!q.IsSupplemental&&q.Status==(int)QuoteStatus.Accepted).Select(q=>(int?)q.QuoteId).FirstOrDefaultAsync();if(quote==null)return BadRequest();var result=await invoices.CreateAsync(new CreateInvoiceDto{RepairRequestId=id,QuoteId=quote.Value},Uid);TempData["LedgerMessage"]=result.Status==CreateInvoiceStatus.Success?"Đã phát hành hóa đơn.":"Chưa thể phát hành. Kiểm tra nghiệm thu, báo giá và thông tin tài khoản ngân hàng cửa hàng.";return result.Status==CreateInvoiceStatus.Success?RedirectToAction(nameof(Detail),new{kind="invoices",id=result.InvoiceId}):RedirectToAction(nameof(Detail),new{kind="completions",id});}
    [HttpGet,Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="1")]
    public async Task<IActionResult> CreateReview(int id){var r=await Eligible().Include(x=>x.Shop).Include(x=>x.RepairRequestService).ThenInclude(x=>x.Service).FirstOrDefaultAsync(x=>x.RepairRequestId==id);if(r==null)return NotFound();var existing=await db.Review.Where(v=>v.RepairRequestId==id).Select(v=>v.ReviewType).ToListAsync();var tech=await db.RepairAssignment.Where(a=>a.RepairRequestId==id&&a.AssignmentStatus==2).Select(a=>new ReviewTarget(a.TechnicianId,a.Technician.User.FullName)).Distinct().ToListAsync();return View(new ReviewForm(id,r.Shop.ShopName,string.Join(", ",r.RepairRequestService.Select(s=>s.Service.ServiceName)),!existing.Contains(1),!existing.Contains(2)&&tech.Count>0,tech));}
    [HttpPost, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1")]
    [RequestSizeLimit(27 * 1024 * 1024)]
    [RequestFormLimits(MultipartBodyLengthLimit = 27 * 1024 * 1024)]
    public async Task<IActionResult> CreateReview(
        int id, int reviewType, int rating, string? comment,
        int? technicianId, List<IFormFile>? images)
    {
        if (!await Eligible().AnyAsync(r => r.RepairRequestId == id))
        {
            return NotFound();
        }

        if (!ModelState.IsValid || reviewType is < 1 or > 2 || rating is < 1 or > 5 || comment?.Length > 2000)
        {
            TempData["LedgerMessage"] = "Vui lòng kiểm tra đối tượng, số sao và nội dung đánh giá.";
            return RedirectToAction(nameof(CreateReview), new { id });
        }

        // Web và Mobile dùng cùng ReviewService; không nhận URL ảnh từ form.
        var dto = new CreateReviewDto
        {
            RepairRequestId = id,
            ReviewType = reviewType,
            Rating = rating,
            Comment = comment,
            TechnicianId = reviewType == 2 ? technicianId : null
        };

        var result = await reviews.CreateAsync(dto, Uid, images);
        TempData["LedgerMessage"] = result.Status switch
        {
            CreateReviewStatus.Success => "Đã gửi đánh giá.",
            CreateReviewStatus.InvalidImages => "Chỉ chọn tối đa 10 ảnh JPEG, PNG hoặc WebP, mỗi ảnh tối đa 3 MiB, tổng tối đa 25 MiB.",
            _ => "Không thể gửi đánh giá. Kiểm tra thông tin hoặc dịch vụ đã được đánh giá."
        };

        return result.Status == CreateReviewStatus.Success
            ? RedirectToAction(nameof(Detail), new { kind = "reviews", id = result.ReviewId })
            : RedirectToAction(nameof(CreateReview), new { id });
    }

    // Chỉ hiển thị URL nội bộ do hệ thống sinh và URL HTTPS cũ.
    private static bool IsDisplayableReviewImage(string url)
    {
        const string prefix = "/api/reviews/images/";
        if (url.StartsWith(prefix, StringComparison.Ordinal) &&
            Guid.TryParseExact(url[prefix.Length..], "D", out _))
        {
            return true;
        }

        return Uri.TryCreate(url, UriKind.Absolute, out var uri) &&
            uri.Scheme == Uri.UriSchemeHttps;
    }

    [HttpPost,Authorize(AuthenticationSchemes=WebAuthentication.Scheme,Roles="2")]
    public async Task<IActionResult> Reply(int id,string replyContent){if(!await Reviews().AnyAsync(r=>r.ReviewId==id))return NotFound();var res=await reviews.ReplyAsync(id,Uid,new CreateReviewReplyDto{ReplyContent=replyContent??""});TempData["LedgerMessage"]=res.Status==CreateReviewReplyStatus.Success?"Đã gửi phản hồi.":"Không thể gửi phản hồi.";return RedirectToAction(nameof(Detail),new{kind="reviews",id});}
}
