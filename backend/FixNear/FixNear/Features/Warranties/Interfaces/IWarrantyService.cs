using System.Security.Claims;
using FixNear.Features.Warranties.DTOs;

namespace FixNear.Features.Warranties.Interfaces;

public interface IWarrantyService
{
    Task<WarrantyResult> ListPolicies(ClaimsPrincipal user, int shopId, int page = 1, int pageSize = 20, int kind = 1);
    Task<WarrantyResult> Set(ClaimsPrincipal user, int shopId, int kind, int catalogId, WarrantyPolicyInput dto);
    Task<WarrantyResult> ListWarranties(ClaimsPrincipal user, int? shopId = null,
        int? repairRequestId = null,
        bool? active = null,
        int page = 1,
        int pageSize = 20);
    Task<WarrantyResult> WarrantyDetail(ClaimsPrincipal user, int id);
    Task<WarrantyResult> CreateRequest(ClaimsPrincipal user, int id, WarrantyClaimInput dto);
    Task<WarrantyResult> ListRequests(ClaimsPrincipal user, int? shopId = null, int? status = null, int page = 1, int pageSize = 20);
    Task<WarrantyResult> RequestDetail(ClaimsPrincipal user, int id);
    Task<WarrantyResult> Assign(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Start(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Complete(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Resolve(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Reject(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Cancel(ClaimsPrincipal user, int id, WarrantyAction dto);
    Task<WarrantyResult> Inspect(ClaimsPrincipal user, int id, WarrantyInspectionInput dto);
    Task<WarrantyResult> ProposeSchedule(ClaimsPrincipal user, int id, WarrantyScheduleInput dto);
    Task<WarrantyResult> RespondSchedule(ClaimsPrincipal user, int id, int scheduleId, WarrantyScheduleResponseInput dto);
    Task<WarrantyResult> CancelSchedule(ClaimsPrincipal user, int id, int scheduleId, WarrantyAction dto);
    Task<WarrantyResult> ListSchedules(ClaimsPrincipal user, DateTimeOffset from, DateTimeOffset to, int? shopId = null, int page = 1, int pageSize = 20);
    Task<WarrantyResult> Feedback(ClaimsPrincipal user, int id, WarrantyFeedbackInput dto);
}
