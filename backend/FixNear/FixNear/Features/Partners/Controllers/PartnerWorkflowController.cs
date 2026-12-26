using FixNear.Features.Partners.Exceptions;
using System.Security.Claims;
using FixNear.Features.Partners.DTOs;
using FixNear.Features.Partners.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Partners.Controllers;

[ApiController, Authorize, Route("api/partner-workflow")]
public sealed class PartnerWorkflowController(
    PartnerWorkflowService workflow,
    ILogger<PartnerWorkflowController> logger) : ControllerBase
{
    // Lấy ID của người dùng đang đăng nhập từ JWT.
    private int Uid => int.Parse(
        User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    // Kiểm tra người dùng hiện tại có quyền Admin hay không.
    private bool Admin => User.IsInRole("4");

    // Hàm xử lý chung cho các API nghiệp vụ đối tác,
    // giúp thống nhất kết quả trả về và xử lý ngoại lệ.
    private async Task<IActionResult> Run<T>(Func<Task<T>> action)
    {
        try
        {
            return Ok(await action());
        }
        catch (WorkflowException ex)
        {
            return StatusCode(ex.Status, new
            {
                message = ex.Message
            });
        }
        catch (DbUpdateException ex)
        {
            logger.LogWarning(ex, "Workflow data conflict");

            return Conflict(new
            {
                message = "Dữ liệu đã thay đổi hoặc trùng lặp. Tải lại và thử lại."
            });
        }
    }

    // =========================================================
    // THÔNG TIN ĐỐI TÁC VÀ QUẢN LÝ CỬA HÀNG
    // =========================================================

    // Lấy thông tin đối tác đang đăng nhập.
    [HttpGet("me")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Me()
        => Run(() => workflow.Me(Uid));

    // Lấy danh sách cửa hàng thuộc quyền sở hữu của đối tác.
    // Hỗ trợ phân trang và lọc theo trạng thái.
    [HttpGet("/api/partners/shops")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> OwnedShops(
        int page = 1,
        int pageSize = 20,
        int? status = null)
        => Run(() => workflow.OwnedShops(Uid, page, pageSize, status));

    // Đăng ký tạo cửa hàng mới.
    [HttpGet("shops/{id:int}/application")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> ReadApplication(int id)
        => Run(() => workflow.ReadShopApplication(Uid, id));

    // Duy trì cả hai đường dẫn API hiện có.
    [HttpPost("shops")]
    [HttpPost("/api/partners/shops")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> CreateShop(NewShopDto dto)
        => Run(() => workflow.CreateShop(Uid, dto));

    // Chỉnh sửa thông tin hồ sơ đăng ký cửa hàng.
    [HttpPut("shops/{shopId:int}/application")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> EditShop(
        int shopId,
        NewShopDto dto)
        => Run(() => workflow.EditShopApplication(Uid, shopId, dto));

    // Tạo yêu cầu xác minh cửa hàng.
    [HttpPost("shops/{shopId:int}/verification")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> VerifyShop(int shopId)
        => Run(() => workflow.NewShopVerification(Uid, shopId));

    // Tạo yêu cầu chuyển nhượng quyền sở hữu cửa hàng.
    [HttpPost("shops/{shopId:int}/transfer")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Transfer(
        int shopId,
        TransferDto dto)
        => Run(() => workflow.NewTransfer(Uid, shopId, dto));

    // Tạo yêu cầu đóng cửa hàng kèm lý do.
    [HttpPost("shops/{shopId:int}/closure")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Close(
        int shopId,
        ReasonDto dto)
        => Run(() => workflow.NewClosure(Uid, shopId, dto));

    // Thay đổi trạng thái hoạt động của cửa hàng.
    // active = true: Hoạt động.
    // active = false: Ngừng hoạt động.
    [HttpPut("shops/{shopId:int}/operational")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Operational(
        int shopId,
        [FromBody] bool active)
        => Run(() => workflow.SetOperational(Uid, shopId, active));


    // =========================================================
    // XÁC MINH KỸ THUẬT VIÊN
    // =========================================================

    // Kỹ thuật viên tạo yêu cầu xác minh hồ sơ cá nhân.
    [HttpPost("technician/verification")]
    [Authorize(Roles = "3")]
    public Task<IActionResult> VerifyTechnician()
        => Run(() => workflow.NewTechnicianVerification(Uid));


    // =========================================================
    // QUẢN LÝ YÊU CẦU NGHIỆP VỤ
    // =========================================================

    // Lấy danh sách yêu cầu theo phạm vi quyền của người dùng.
    // Hỗ trợ phân trang, lọc theo trạng thái và loại yêu cầu.
    [HttpPost("technicians/specializations")]
    [Authorize(Roles = "3")]
    [RequestSizeLimit(26 * 1024 * 1024)]
    [RequestFormLimits(MultipartBodyLengthLimit = 26 * 1024 * 1024)]
    [Consumes("multipart/form-data")]
    public Task<IActionResult> Specializations([FromForm] SpecializationChangeDto dto)
        => Run(() => workflow.RequestSpecializationChange(Uid, dto));

    [HttpGet("requests")]
    [Authorize(Roles = "2,3,4")]
    public Task<IActionResult> Requests(
        int page = 1,
        int? state = null,
        int? kind = null)
        => Run(() => workflow.List(Uid, Admin, page, state, kind));

    // Xem thông tin chi tiết của một yêu cầu.
    [HttpGet("requests/{id:int}")]
    [Authorize(Roles = "2,3,4")]
    public Task<IActionResult> Detail(int id)
        => Run(() => workflow.Detail(Uid, Admin, id));

    // Người nhận chuyển nhượng đồng ý tiếp nhận cửa hàng.
    [HttpPost("requests/{id:int}/accept")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Accept(int id)
        => Run(() => workflow.AcceptTransfer(Uid, id, true));

    // Người nhận chuyển nhượng từ chối tiếp nhận cửa hàng.
    [HttpPost("requests/{id:int}/decline")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> Decline(int id)
        => Run(() => workflow.AcceptTransfer(Uid, id, false));

    // Gửi yêu cầu để chuyển sang quy trình xét duyệt.
    [HttpPost("requests/{id:int}/submit")]
    [Authorize(Roles = "2,3")]
    public Task<IActionResult> Submit(int id)
        => Run(() => workflow.Submit(Uid, id));

    // Hủy yêu cầu đã tạo.
    // Điều kiện được phép hủy do Service xử lý.
    [HttpPost("requests/{id:int}/cancel")]
    [Authorize(Roles = "2,3")]
    public Task<IActionResult> Cancel(int id)
        => Run(() => workflow.Cancel(Uid, id));

    // Admin xét duyệt yêu cầu nghiệp vụ.
    [HttpPost("requests/{id:int}/review")]
    [Authorize(Roles = "4")]
    public Task<IActionResult> Review(
        int id,
        ReviewDto dto)
        => Run(() => workflow.Review(Uid, id, dto));


    // =========================================================
    // QUẢN LÝ TÀI LIỆU VÀ GIẤY TỜ XÁC MINH
    // =========================================================

    // Tải lên tài liệu minh chứng cho yêu cầu.
    // Sử dụng multipart/form-data.
    // Giới hạn tổng kích thước request là 6 MB.
    [HttpPost("requests/{id:int}/documents")]
    [Authorize(Roles = "2,3")]
    [RequestSizeLimit(6 * 1024 * 1024)]
    [Consumes("multipart/form-data")]
    public Task<IActionResult> Upload(
        int id,
        [FromForm] string documentType,
        IFormFile file)
        => Run(() => workflow.Upload(Uid, id, documentType, file));

    // Tải xuống tài liệu theo phạm vi quyền truy cập.
    // Không lưu tài liệu xác minh vào bộ nhớ đệm.
    [HttpGet("documents/{id:int}")]
    [Authorize(Roles = "2,3,4")]
    [ResponseCache(
        NoStore = true,
        Location = ResponseCacheLocation.None)]
    public async Task<IActionResult> Download(int id)
    {
        try
        {
            var d = await workflow.Download(Uid, Admin, id);

            // Ngăn trình duyệt tự suy đoán kiểu nội dung của tệp.
            Response.Headers["X-Content-Type-Options"] = "nosniff";

            // Trả về tài liệu dưới dạng tệp tải xuống.
            return File(
                d.Content,
                "application/octet-stream",
                d.FileName);
        }
        catch (WorkflowException ex)
        {
            return StatusCode(ex.Status, new
            {
                message = ex.Message
            });
        }
    }


    // =========================================================
    // QUẢN LÝ TÀI KHOẢN QUẢN LÝ CỬA HÀNG
    // =========================================================

    // Chủ cửa hàng tạo tài khoản quản lý cho cửa hàng tương ứng.
    // Duy trì cả đường dẫn API nghiệp vụ và API đăng ký tài khoản.
    [HttpPost("shops/{shopId:int}/managers")]
    [HttpPost("/api/auth/register/manager/{shopId:int}")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> CreateManager(
        int shopId,
        CreateManagerDto dto)
        => Run(() => workflow.CreateManager(Uid, shopId, dto));

    // Khôi phục tài khoản quản lý của cửa hàng.
    [HttpPost("shops/{shopId:int}/managers/{userId:int}/restore")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> RestoreManager(
        int shopId,
        int userId)
        => Run(() => workflow.RestoreManager(Uid, shopId, userId));

    // Gửi lại thông tin kích hoạt tài khoản cho quản lý.
    [HttpPost("shops/{shopId:int}/managers/{userId:int}/resend")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> ResendManager(
        int shopId,
        int userId)
        => Run(() => workflow.ResendManager(Uid, shopId, userId));

    // Luồng Web: chủ cửa hàng nhận mã qua email của chính mình và đặt mật khẩu.
    [HttpPost("shops/{shopId:int}/managers/owner-create")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> CreateManagerForOwner(int shopId, CreateManagerDto dto)
        => Run(() => workflow.CreateManager(Uid, shopId, dto, ownerManaged: true));

    [HttpPost("shops/{shopId:int}/managers/{userId:int}/owner-resend")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> ResendManagerForOwner(int shopId, int userId)
        => Run(() => workflow.ResendManager(Uid, shopId, userId, ownerManaged: true));

    [HttpPost("shops/{shopId:int}/managers/{userId:int}/owner-restore")]
    [Authorize(Roles = "2")]
    public Task<IActionResult> RestoreManagerForOwner(int shopId, int userId)
        => Run(() => workflow.RestoreManager(Uid, shopId, userId, ownerManaged: true));

    [HttpPost("shops/{shopId:int}/managers/{userId:int}/owner-activate")]
    [Authorize(Roles = "2")]
    [EnableRateLimiting("manager-activation")]
    public Task<IActionResult> ActivateManagerForOwner(int shopId, int userId, OwnerActivateManagerDto dto)
        => Run(() => workflow.ActivateManagerForOwner(Uid, shopId, userId, dto));

    // Kích hoạt tài khoản quản lý cửa hàng.
    // Không yêu cầu đăng nhập vì tài khoản chưa được kích hoạt.
    // Áp dụng Rate Limiting để hạn chế việc gửi yêu cầu liên tục.
    [HttpPost("managers/activate")]
    [HttpPost("/api/auth/register/manager/activate")]
    [AllowAnonymous]
    [EnableRateLimiting("manager-activation")]
    public Task<IActionResult> ActivateManager(ActivateManagerDto dto)
        => Run(() => workflow.ActivateManager(dto));
}
