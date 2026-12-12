using Microsoft.Data.SqlClient;
using Microsoft.EntityFrameworkCore;
using FixNear.Features.Warranties.DTOs;
using FixNear.Features.Warranties.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace FixNear.Features.Warranties.Controllers;

// Controller chỉ tiếp nhận HTTP, kiểm tra vai trò và trả kết quả nghiệp vụ.
[ApiController, Authorize]
public sealed class WarrantiesController(IWarrantyService service, ILogger<WarrantiesController> logger) : ControllerBase
{
    private async Task<IActionResult> Execute(Func<Task<WarrantyResult>> action)
    {
        try
        {
            var result = await action();
            return StatusCode(result.StatusCode, result.Body);
        }
        catch (DbUpdateException ex) when (ex.InnerException is SqlException sql && IsConflict(sql.Number))
        {
            logger.LogWarning("Warranty SQL conflict {Number}", sql.Number);
            return Conflict(new { message = ConflictMessage(sql.Number), code = sql.Number });
        }
        catch (SqlException ex) when (IsConflict(ex.Number))
        {
            logger.LogWarning("Warranty SQL conflict {Number}", ex.Number);
            return Conflict(new { message = ConflictMessage(ex.Number), code = ex.Number });
        }
    }

    private static string ConflictMessage(int number) => number switch
    {
        51301 => "Phân công kỹ thuật viên hoặc trạng thái bảo hành đã thay đổi. Tải lại yêu cầu.",
        51302 => "Kỹ thuật viên có lịch sửa chữa hoặc bảo hành trùng khung giờ.",
        51303 => "SQL Server yêu cầu lịch nằm trong ca làm việc. Kiểm tra ca đã tạo và bản cập nhật Upgrade_V32_Warranty_Shift.sql.",
        51304 => "Khách hàng có lịch đã xác nhận trùng khung giờ.",
        51305 => "Ca làm việc còn gắn với lịch bảo hành hiện hành.",
        2601 or 2627 => "Đã có lịch bảo hành hiện hành hoặc dữ liệu bị trùng. Tải lại yêu cầu.",
        _ => "Có thao tác đồng thời. Vui lòng tải lại và thử lại."
    };

    private static bool IsConflict(int number) => number is 1205 or 2601 or 2627 or 51301 or 51302 or 51303 or 51304 or 51305;

    [HttpGet("~/api/shops/{shopId:int}/warranty-policies"), Authorize(Roles = "2,4")]
    public async Task<IActionResult> ListPolicies(int shopId, int page = 1, int pageSize = 20, int kind = 1)
        => await Execute(() => service.ListPolicies(User, shopId, page, pageSize, kind));

    [HttpPut("~/api/shops/{shopId:int}/warranty-policies/{kind:int}/{catalogId:int}"), Authorize(Roles = "2,4"), Authorize(Roles = "2")]
    public async Task<IActionResult> Set(int shopId, int kind, int catalogId, WarrantyPolicyInput dto)
        => await Execute(() => service.Set(User, shopId, kind, catalogId, dto));

    [HttpGet("~/api/warranties"), Authorize(Roles = "1,2,4")]
    public async Task<IActionResult> ListWarranties(
        int? shopId = null,
        int? repairRequestId = null,
        bool? active = null,
        int page = 1,
        int pageSize = 20)
        => await Execute(() => service.ListWarranties(User, shopId, repairRequestId, active, page, pageSize));

    [HttpGet("~/api/warranties/{id:int}"), Authorize(Roles = "1,2,4")]
    public async Task<IActionResult> WarrantyDetail(int id)
        => await Execute(() => service.WarrantyDetail(User, id));

    [HttpPost("~/api/warranties/{id:int}/requests"), Authorize(Roles = "1,2,4"), Authorize(Roles = "1")]
    public async Task<IActionResult> CreateRequest(int id, WarrantyClaimInput dto)
        => await Execute(() => service.CreateRequest(User, id, dto));

    [HttpGet("~/api/warranty-requests"), Authorize(Roles = "1,2,3,4")]
    public async Task<IActionResult> ListRequests(int? shopId = null, int? status = null, int page = 1, int pageSize = 20)
        => await Execute(() => service.ListRequests(User, shopId, status, page, pageSize));

    [HttpGet("~/api/warranty-requests/{id:int}"), Authorize(Roles = "1,2,3,4")]
    public async Task<IActionResult> RequestDetail(int id)
        => await Execute(() => service.RequestDetail(User, id));

    [HttpPost("~/api/warranty-requests/{id:int}/assign"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "2")]
    public async Task<IActionResult> Assign(int id, WarrantyAction dto)
        => await Execute(() => service.Assign(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/start"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "3")]
    public async Task<IActionResult> Start(int id, WarrantyAction dto)
        => await Execute(() => service.Start(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/complete"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "3")]
    public async Task<IActionResult> Complete(int id, WarrantyAction dto)
        => await Execute(() => service.Complete(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/resolve"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "2")]
    public async Task<IActionResult> Resolve(int id, WarrantyAction dto)
        => await Execute(() => service.Resolve(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/reject"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "2")]
    public async Task<IActionResult> Reject(int id, WarrantyAction dto)
        => await Execute(() => service.Reject(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/cancel"), Authorize(Roles = "1,2,3,4"), Authorize(Roles = "1")]
    public async Task<IActionResult> Cancel(int id, WarrantyAction dto)
        => await Execute(() => service.Cancel(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/inspection"), Authorize(Roles = "3")]
    public async Task<IActionResult> Inspect(int id, WarrantyInspectionInput dto)
        => await Execute(() => service.Inspect(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/schedules"), Authorize(Roles = "2")]
    public async Task<IActionResult> ProposeSchedule(int id, WarrantyScheduleInput dto)
        => await Execute(() => service.ProposeSchedule(User, id, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/schedules/{scheduleId:int}/respond"), Authorize(Roles = "1")]
    public async Task<IActionResult> RespondSchedule(int id, int scheduleId, WarrantyScheduleResponseInput dto)
        => await Execute(() => service.RespondSchedule(User, id, scheduleId, dto));

    [HttpPost("~/api/warranty-requests/{id:int}/schedules/{scheduleId:int}/cancel"), Authorize(Roles = "2")]
    public async Task<IActionResult> CancelSchedule(int id, int scheduleId, WarrantyAction dto)
        => await Execute(() => service.CancelSchedule(User, id, scheduleId, dto));

    [HttpGet("~/api/warranty-schedules"), Authorize(Roles = "1,2,3,4")]
    public async Task<IActionResult> ListSchedules(DateTimeOffset from, DateTimeOffset to, int? shopId = null, int page = 1, int pageSize = 20)
        => await Execute(() => service.ListSchedules(User, from, to, shopId, page, pageSize));

    [HttpPost("~/api/warranty-requests/{id:int}/feedback"), Authorize(Roles = "1")]
    public async Task<IActionResult> Feedback(int id, WarrantyFeedbackInput dto)
        => await Execute(() => service.Feedback(User, id, dto));

}
