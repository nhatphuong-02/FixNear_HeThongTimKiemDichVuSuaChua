using FixNear.Infrastructure.Security;
using FixNear.Features.Warranties.Services;
using FixNear.Domain.Enums;
using FixNear.Domain.Models.Notifications;
using FixNear.Domain.Models.Quotes;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.ServiceCatalog;
using FixNear.Features.Quotes.DTOs;
using FixNear.Features.Quotes.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;
using System.Data;
using System.Text.Json;

namespace FixNear.Features.Quotes.Services;

public sealed class QuoteService : IQuoteService
{
    private readonly FixNearDbContext _db;

    public QuoteService(FixNearDbContext db)
    {
        _db = db;
    }

    // Kỹ thuật viên tạo báo giá sau khảo sát
    public async Task<CreateQuoteResult> CreateAsync(
        int userId, CreateQuoteDto request)
    {
        if (request == null || request.RepairRequestId <= 0 || request.Details == null ||
            request.Details.Count is < 1 or > 100 || request.Details.Any(d => d == null) ||
            (request.ValidUntil.HasValue && request.ValidUntil.Value <= DateTime.UtcNow))
            return Fail(CreateQuoteStatus.InvalidData);

        await using var tx = await _db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var assignment = await _db.RepairAssignment
            .AsNoTracking()
            .Where(a =>
                a.RepairRequestId == request.RepairRequestId &&
                a.Technician.UserId == userId)
            .OrderByDescending(a => a.RepairAssignmentId)
            .FirstOrDefaultAsync();

        if (assignment == null)
            return Fail(CreateQuoteStatus.NotFound);

        if (assignment.AssignmentStatus !=
            (int)RepairAssignmentStatus.Accepted)
            return Fail(CreateQuoteStatus.AssignmentNotAccepted);

        var repair = await _db.RepairRequest
            .FirstOrDefaultAsync(r =>
                r.RepairRequestId == request.RepairRequestId);

        // Báo giá bổ sung chỉ được lập khi Repair đang tiến hành,
        // không thay đổi trạng thái Repair và không đụng báo giá gốc.
        if (repair == null ||
            (repair.Status != (int)RepairRequestStatus.Inspecting &&
             repair.Status != (int)RepairRequestStatus.Quoted &&
             repair.Status != (int)RepairRequestStatus.Repairing))
            return Fail(CreateQuoteStatus.InvalidData);

        if (!await _db.TechnicianShop.AnyAsync(t => t.TechnicianId == assignment.TechnicianId &&
            t.ShopId == repair.ShopId && t.Status == TechnicianShopStatus.Active && t.LeftAt == null) ||
            !await _db.TechnicianProfile.AnyAsync(t => t.TechnicianId == assignment.TechnicianId &&
                t.User.Status == 1 && t.TechnicianStatus == 1))
            return Fail(CreateQuoteStatus.AssignmentNotAccepted);

        bool supplemental = repair.Status == (int)RepairRequestStatus.Repairing;
        if (supplemental && !await _db.Quote.AnyAsync(q =>
            q.RepairRequestId == request.RepairRequestId &&
            !q.IsSupplemental && q.Status == (int)QuoteStatus.Accepted &&
            q.CustomerResponse == (int)QuoteCustomerResponse.Accepted))
            return Fail(CreateQuoteStatus.InvalidData);

        bool hasReport = await _db.RepairReport
            .AnyAsync(r =>
                r.RepairRequestId == request.RepairRequestId &&
                r.TechnicianId == assignment.TechnicianId);

        if (!hasReport)
            return Fail(CreateQuoteStatus.SurveyNotFound);

        var now = DateTime.UtcNow;
        bool existingOpenQuote = supplemental
            ? await _db.Quote.AnyAsync(q =>
                q.RepairRequestId == request.RepairRequestId &&
                q.IsSupplemental &&
                (q.Status == (int)QuoteStatus.Draft ||
                 q.Status == (int)QuoteStatus.Sent) &&
                (!q.ValidUntil.HasValue || q.ValidUntil.Value > now))
            : await _db.Quote.AnyAsync(q =>
                q.RepairRequestId == request.RepairRequestId &&
                !q.IsSupplemental &&
                (q.Status == (int)QuoteStatus.Accepted ||
                 ((q.Status == (int)QuoteStatus.Draft || q.Status == (int)QuoteStatus.Sent) &&
                  (!q.ValidUntil.HasValue || q.ValidUntil.Value > now))));

        if (existingOpenQuote)
            return Fail(CreateQuoteStatus.InvalidData);

        var built = await BuildDetailsAsync(repair.ShopId, request.Details, false);
        if (built.Status != CreateQuoteStatus.Success) return Fail(built.Status);
        var details = built.Details;
        var total = built.Total;
        // Báo giá đã gửi hết hạn: quay về bước lập báo giá, giữ nguyên báo cáo khảo sát.
        // Không thay đổi báo giá cũ, thời hạn hoặc phản hồi đã lưu.
        var resetQuoted = repair.Status == (int)RepairRequestStatus.Quoted;
        if (resetQuoted)
        {
            repair.Status = (int)RepairRequestStatus.Inspecting;
            repair.UpdatedAt = now;
        }

        var quote = new Quote
        {
            RepairRequestId = request.RepairRequestId,
            TechnicianId = assignment.TechnicianId,
            QuoteNumber = "BG-" +
                Guid.NewGuid().ToString("N")[..16],
            TotalAmount = total,
            Status = (int)QuoteStatus.Draft,
            IsSupplemental = supplemental,
            ValidUntil = request.ValidUntil,
            CreatedAt = now
        };

        foreach (var detail in details)
            quote.QuoteDetail.Add(detail);

        quote.QuoteHistory.Add(new QuoteHistory
        {
            ChangedByUserId = userId,
            OldStatus = null,
            NewStatus = (int)QuoteStatus.Draft,
            ChangeNote = supplemental
                ? "Kỹ thuật viên tạo báo giá phát sinh"
                : "Kỹ thuật viên tạo báo giá",
            SnapshotTotalAmount = total,
            CreatedAt = now
        });

        _db.Quote.Add(quote);
        if (resetQuoted) await SetHistoryUserAsync(userId);
        try
        {
            await _db.SaveChangesAsync();
        }
        finally
        {
            if (resetQuoted) await ClearHistoryUserAsync();
        }

        await CaptureSnapshotAsync( quote.QuoteId, userId, "Created", false);

        // Thông báo Manager kiểm tra báo giá
        var managerIds = await GetShopManagersAsync(repair.ShopId);

        var technicianName = await _db.TechnicianProfile
            .Where(t => t.TechnicianId == assignment.TechnicianId)
            .Select(t => t.User.FullName)
            .FirstAsync();

        await AddNotificationAsync(
            "QUOTE_CREATED",
            managerIds,
            quote.QuoteId,
            new Dictionary<string, string>
            {
                ["TechnicianName"] = technicianName,
                ["QuoteNumber"] = quote.QuoteNumber,
                ["RequestId"] = repair.RepairRequestId.ToString(),
                ["TotalAmount"] = FormatAmount(total)
            });

        await _db.SaveChangesAsync();
        await tx.CommitAsync();

        return new CreateQuoteResult
        {
            Status = CreateQuoteStatus.Success,
            QuoteId = quote.QuoteId,
            TotalAmount = total
        };
    }

    private async Task<(CreateQuoteStatus Status, List<QuoteDetail> Details, decimal Total)> BuildDetailsAsync(
        int shopId, IEnumerable<CreateQuoteDetailDto> items, bool allowOverride)
    {
        // Kiểm tra từng hạng mục báo giá
        var details = new List<QuoteDetail>();
        decimal total = 0;
        var now = DateTime.UtcNow;


        foreach (var item in items)
        {
            if (item.Quantity <= 0 ||
                item.Quantity > 9999999999999999.99m ||
                decimal.Round(item.Quantity, 2) != item.Quantity ||
                item.Description?.Length > 500)
                return (CreateQuoteStatus.InvalidData, details, 0);

            decimal? unitPrice = null;
            bool validReferences = false;

            switch ((QuoteItemType)item.ItemType)
            {
                case QuoteItemType.Service:
                    {
                        validReferences =
                            item.ServiceRefId.HasValue &&
                            !item.RepairItemRefId.HasValue &&
                            !item.RepairPartRefId.HasValue;

                        if (!validReferences)
                            break;

                        int serviceId = item.ServiceRefId!.Value;

                        // Chỉ lấy giá dịch vụ của Shop đang xử lý
                        var nowPrice = DateTime.UtcNow;

                        unitPrice = await _db.ServicePrice
                            .AsNoTracking()
                            .Where(sp =>
                                sp.ShopService.ShopId == shopId &&
                                sp.ShopService.ServiceId == serviceId &&
                                sp.ShopService.IsActive &&
                                sp.ShopService.Service.IsActive &&
                                sp.IsActive &&
                                sp.EffectiveFrom <= nowPrice &&
                                (sp.EffectiveTo == null ||
                                 sp.EffectiveTo > nowPrice))
                            .Select(sp => (decimal?)sp.Price)
                            .FirstOrDefaultAsync();

                        break;
                    }

                case QuoteItemType.RepairItem:
                    {
                        validReferences =
                            item.RepairItemRefId.HasValue &&
                            !item.ServiceRefId.HasValue &&
                            !item.RepairPartRefId.HasValue;

                        if (!validReferences)
                            break;

                        int repairItemId = item.RepairItemRefId!.Value;

                        // Giá công sửa chữa do Shop thiết lập
                        unitPrice = await _db.ShopRepairItem
                            .AsNoTracking()
                            .Where(si =>
                                si.ShopId == shopId &&
                                si.RepairItemId == repairItemId &&
                                si.IsActive &&
                                si.RepairItem.IsActive)
                            .Select(si => (decimal?)si.Price)
                            .FirstOrDefaultAsync();

                        break;
                    }

                case QuoteItemType.RepairPart:
                    {
                        validReferences =
                            item.RepairPartRefId.HasValue &&
                            !item.ServiceRefId.HasValue &&
                            !item.RepairItemRefId.HasValue;

                        if (!validReferences)
                            break;

                        int repairPartId = item.RepairPartRefId!.Value;

                        // Giá linh kiện do Shop thiết lập
                        unitPrice = await _db.ShopRepairPart
                            .AsNoTracking()
                            .Where(sp =>
                                sp.ShopId == shopId &&
                                sp.RepairPartId == repairPartId &&
                                sp.IsActive &&
                                sp.RepairPart.IsActive)
                            .Select(sp => (decimal?)sp.Price)
                            .FirstOrDefaultAsync();

                        break;
                    }

                default:
                    return (CreateQuoteStatus.InvalidItem, details, 0);
            }

            if (!validReferences ||
                !unitPrice.HasValue ||
                unitPrice.Value < 0)
                return (CreateQuoteStatus.InvalidItem, details, 0);

            // Only the shop manager/owner edit workflow can supply a custom price.
            if (allowOverride && item is UpdateQuoteDetailDto edited && edited.UnitPrice.HasValue)
            {
                var value = edited.UnitPrice.Value;
                if (value < 0 || value > 9999999999999999.99m || decimal.Round(value, 2) != value)
                    return (CreateQuoteStatus.InvalidData, details, 0);
                unitPrice = value;
            }

            decimal amount;

            try
            {
                amount = Math.Round(
                    checked(item.Quantity * unitPrice.Value),
                    2,
                    MidpointRounding.AwayFromZero);

                total = checked(total + amount);
            }
            catch (OverflowException)
            {
                return (CreateQuoteStatus.InvalidData, details, 0);
            }

            details.Add(new QuoteDetail
            {
                ItemType = item.ItemType,
                ServiceRefId = item.ServiceRefId,
                RepairItemRefId = item.RepairItemRefId,
                RepairPartRefId = item.RepairPartRefId,
                Description = item.Description?.Trim(),
                Quantity = item.Quantity,

                // Catalog price or explicitly authorized manager override
                UnitPrice = unitPrice.Value,

                CreatedAt = now
            });
        }


        if (total > 9999999999999999.99m)
            return (CreateQuoteStatus.InvalidData, details, 0);

        return (CreateQuoteStatus.Success, details, total);
    }

    // Owner/Manager may replace draft items, never mutate a quote visible to the customer.
    public async Task<CreateQuoteResult> UpdateDraftAsync(int quoteId, int userId, UpdateQuoteDto request)
    {
        if (request.Details == null || request.Details.Count is < 1 or > 100 ||
            request.Details.Any(d => d == null) || string.IsNullOrWhiteSpace(request.Reason) ||
            request.Reason.Trim().Length > 350 ||
            (request.ValidUntil.HasValue && (request.ValidUntil.Value.Kind != DateTimeKind.Utc || request.ValidUntil.Value <= DateTime.UtcNow)))
            return Fail(CreateQuoteStatus.InvalidData);

        await using var tx = await _db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        var quote = await _db.Quote.Include(q => q.RepairRequest).ThenInclude(r => r.Shop)
            .FirstOrDefaultAsync(q => q.QuoteId == quoteId && _db.ShopMember.Any(sm =>
                sm.ShopId == q.RepairRequest.ShopId && sm.Manager.UserId == userId && sm.Manager.User.Status == 1 &&
                sm.Status == ShopMemberStatus.Active && sm.LeftAt == null &&
                (sm.ShopRole == ShopRole.Owner || sm.ShopRole == ShopRole.Manager)));
        if (quote == null) return Fail(CreateQuoteStatus.NotFound);
        if (quote.Status != (int)QuoteStatus.Draft || quote.CustomerResponse.HasValue ||
            !quote.RepairRequest.Shop.IsVerified || quote.RepairRequest.Shop.Status is not (1 or 2 or 5) ||
            quote.RepairRequest.Status != (quote.IsSupplemental ? (int)RepairRequestStatus.Repairing : (int)RepairRequestStatus.Inspecting))
            return Fail(CreateQuoteStatus.InvalidStatus);
        if (await _db.Quote.AnyAsync(q => q.RepairRequestId == quote.RepairRequestId &&
            q.IsSupplemental == quote.IsSupplemental && q.QuoteId > quote.QuoteId))
            return Fail(CreateQuoteStatus.InvalidStatus);
        // UpdatedAt is optional for older clients. New clients should pass it for stale-edit protection.
        if (request.ExpectedUpdatedAt.HasValue && quote.UpdatedAt != request.ExpectedUpdatedAt.Value)
            return Fail(CreateQuoteStatus.InvalidStatus);

        var built = await BuildDetailsAsync(quote.RepairRequest.ShopId, request.Details, true);
        if (built.Status != CreateQuoteStatus.Success) return Fail(built.Status);
        if (!await _db.QuoteVersions.AnyAsync(v=>v.QuoteId==quoteId))
            await CaptureSnapshotAsync( quoteId, userId, "Baseline before first V7 edit", false);
        var previousTotal = quote.TotalAmount;
        // Delete first so the existing SQL trigger never sums old and replacement rows together.
        await _db.QuoteDetail.Where(d => d.QuoteId == quoteId).ExecuteDeleteAsync();
        foreach (var d in built.Details) { d.QuoteId = quoteId; _db.QuoteDetail.Add(d); }
        var now = DateTime.UtcNow;
        quote.ValidUntil = request.ValidUntil;
        quote.TotalAmount = built.Total;
        quote.UpdatedAt = now;
        _db.QuoteHistory.Add(new QuoteHistory
        {
            QuoteId = quoteId, ChangedByUserId = userId,
            OldStatus = (int)QuoteStatus.Draft, NewStatus = (int)QuoteStatus.Draft,
            SnapshotTotalAmount = built.Total, CreatedAt = now,
            ChangeNote = $"Quản lý sửa báo giá ({previousTotal:0.00} -> {built.Total:0.00}): {request.Reason.Trim()}"
        });
        await _db.SaveChangesAsync();
        await CaptureSnapshotAsync( quoteId, userId, request.Reason.Trim(), false);
        await tx.CommitAsync();
        return new CreateQuoteResult { Status = CreateQuoteStatus.Success, QuoteId = quoteId, TotalAmount = built.Total };
    }

    // Xem chi tiết báo giá theo quyền người đăng nhập
    public async Task<QuoteResponseDto?> GetByIdAsync(
        int quoteId, int userId, int roleType)
    {
        if (quoteId <= 0)
            return null;

        var query = _db.Quote
            .AsNoTracking()
            .AsSplitQuery()
            .Include(q => q.QuoteDetail).ThenInclude(d => d.ServiceRef)
            .Include(q => q.QuoteDetail).ThenInclude(d => d.RepairItemRef)
            .Include(q => q.QuoteDetail).ThenInclude(d => d.RepairPartRef)
            .Include(q => q.RepairRequest)
            .Include(q => q.QuoteHistory)
            .Where(q => q.QuoteId == quoteId);

        query = roleType switch
        {
            (int)RoleType.Technician =>
                query.Where(q => q.Technician.UserId == userId),

            (int)RoleType.Manager =>
                query.Where(q => _db.ShopMember.Any(sm =>
                    sm.ShopId == q.RepairRequest.ShopId &&
                    sm.Manager.UserId == userId &&
                    sm.Status == ShopMemberStatus.Active &&
                    sm.LeftAt == null &&
                    (sm.ShopRole == ShopRole.Owner ||
                     sm.ShopRole == ShopRole.Manager))),

            (int)RoleType.Customer =>
                query.Where(q =>
                    q.RepairRequest.Customer.UserId == userId &&
                    q.Status != (int)QuoteStatus.Draft),

            _ => query.Where(q => false)
        };

        var quote = await query.FirstOrDefaultAsync();

        if (quote == null)
            return null;

        return new QuoteResponseDto
        {
            QuoteId = quote.QuoteId,
            RepairRequestId = quote.RepairRequestId,
            TechnicianId = quote.TechnicianId,
            QuoteNumber = quote.QuoteNumber,
            TotalAmount = quote.TotalAmount,
            TravelFee = quote.IsSupplemental ? 0m : quote.RepairRequest.TravelFee,
            PlatformFee = quote.IsSupplemental ? 0m : quote.RepairRequest.PlatformFee,
            Status = quote.Status,
            IsSupplemental = quote.IsSupplemental,
            CustomerResponse = quote.CustomerResponse,
            CustomerResponseAt = quote.CustomerResponseAt,
            ValidUntil = quote.ValidUntil,
            CreatedAt = quote.CreatedAt,
            UpdatedAt = quote.UpdatedAt,

            Details = quote.QuoteDetail
                .OrderBy(d => d.QuoteDetailId)
                .Select(d => new QuoteDetailResponseDto
                {
                    QuoteDetailId = d.QuoteDetailId,
                    ItemType = d.ItemType,
                    ServiceRefId = d.ServiceRefId,
                    RepairItemRefId = d.RepairItemRefId,
                    RepairPartRefId = d.RepairPartRefId,
                    ItemName = d.ServiceRef != null ? d.ServiceRef.ServiceName : d.RepairItemRef != null ? d.RepairItemRef.ItemName : d.RepairPartRef != null ? d.RepairPartRef.PartName : d.Description,
                    Description = d.Description,
                    Quantity = d.Quantity,
                    UnitPrice = d.UnitPrice,
                    Amount = d.Amount, WarrantyDays = d.WarrantyDays, WarrantyTerms = d.WarrantyTerms
                })
                .ToList(),

            History = quote.QuoteHistory
                .Where(h => roleType != (int)RoleType.Customer || h.NewStatus != (int)QuoteStatus.Draft)
                .OrderBy(h => h.QuoteHistoryId)
                .Select(h => new QuoteHistoryResponseDto
                {
                    QuoteHistoryId = h.QuoteHistoryId,
                    ChangedByUserId = roleType == (int)RoleType.Customer ? null : h.ChangedByUserId,
                    OldStatus = h.OldStatus,
                    NewStatus = h.NewStatus,
                    ChangeNote =
                        roleType == (int)RoleType.Customer
                            ? null
                            : h.ChangeNote,
                    SnapshotTotalAmount = h.SnapshotTotalAmount,
                    CreatedAt = h.CreatedAt
                })
                .ToList()
        };
    }

    // Manager kiểm tra và gửi báo giá tới Customer
    public async Task<SendQuoteResult> SendAsync(
        int quoteId, int userId)
    {
        await using var tx = await _db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var quote = await _db.Quote
            .Include(q => q.RepairRequest).ThenInclude(r => r.Shop)
            .FirstOrDefaultAsync(q =>
                q.QuoteId == quoteId &&
                _db.ShopMember.Any(sm =>
                    sm.ShopId == q.RepairRequest.ShopId &&
                    sm.Manager.UserId == userId &&
                    sm.Status == ShopMemberStatus.Active &&
                    sm.LeftAt == null &&
                    (sm.ShopRole == ShopRole.Owner ||
                     sm.ShopRole == ShopRole.Manager)));

        if (quote == null)
            return SendQuoteResult.NotFound;

        if (quote.Status != (int)QuoteStatus.Draft ||
            !quote.RepairRequest.Shop.IsVerified || quote.RepairRequest.Shop.Status is not (1 or 2 or 5) ||
            quote.RepairRequest.Status !=
                (quote.IsSupplemental
                    ? (int)RepairRequestStatus.Repairing
                    : (int)RepairRequestStatus.Inspecting) ||
            (quote.ValidUntil.HasValue &&
             quote.ValidUntil.Value <= DateTime.UtcNow))
            return SendQuoteResult.InvalidStatus;

        var customerUserId = await _db.CustomerProfile
            .Where(c => c.CustomerId == quote.RepairRequest.CustomerId)
            .Select(c => c.UserId)
            .FirstAsync();

        var now = DateTime.UtcNow;

        await FixNear.Features.Warranties.Services.WarrantyIssuance.SnapshotTerms(_db, quote.QuoteId, quote.RepairRequest.ShopId);
        quote.Status = (int)QuoteStatus.Sent;
        quote.UpdatedAt = now;

        quote.QuoteHistory.Add(new QuoteHistory
        {
            ChangedByUserId = userId,
            OldStatus = (int)QuoteStatus.Draft,
            NewStatus = (int)QuoteStatus.Sent,
            ChangeNote = "Manager gửi báo giá cho khách hàng",
            SnapshotTotalAmount = quote.TotalAmount,
            CreatedAt = now
        });

        // Ghi người thao tác cho trigger Repair
        await SetHistoryUserAsync(userId);

        try
        {
            if (!quote.IsSupplemental)
            {
                quote.RepairRequest.Status =
                    (int)RepairRequestStatus.Quoted;
                quote.RepairRequest.UpdatedAt = now;
            }

            await AddNotificationAsync(
                "QUOTE_UPDATED",
                new[] { customerUserId },
                quote.QuoteId,
                QuoteValues(quote));

            await _db.SaveChangesAsync();
            await CaptureSnapshotAsync( quoteId, userId, "Sent to customer", true);
            await tx.CommitAsync();

            return SendQuoteResult.Success;
        }
        finally
        {
            await ClearHistoryUserAsync();
        }
    }

    // Customer chấp nhận báo giá
    public async Task<AcceptQuoteResult> AcceptQuoteAsync(
        int quoteId, int userId)
    {
        await using var tx = await _db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var quote = await _db.Quote
            .Include(q => q.RepairRequest)
            .FirstOrDefaultAsync(q =>
                q.QuoteId == quoteId &&
                q.RepairRequest.Customer.UserId == userId);

        if (quote == null)
            return AcceptQuoteResult.NotFound;

        if (quote.Status != (int)QuoteStatus.Sent ||
            quote.CustomerResponse.HasValue ||
            quote.RepairRequest.Status !=
                (quote.IsSupplemental
                    ? (int)RepairRequestStatus.Repairing
                    : (int)RepairRequestStatus.Quoted))
            return AcceptQuoteResult.InvalidStatus;

        var now = DateTime.UtcNow;

        if (quote.ValidUntil.HasValue &&
            quote.ValidUntil.Value <= now)
            return AcceptQuoteResult.Expired;

        quote.Status = (int)QuoteStatus.Accepted;
        quote.CustomerResponse =
            (int)QuoteCustomerResponse.Accepted;
        quote.CustomerResponseAt = now;
        quote.UpdatedAt = now;

        quote.QuoteHistory.Add(new QuoteHistory
        {
            ChangedByUserId = userId,
            OldStatus = (int)QuoteStatus.Sent,
            NewStatus = (int)QuoteStatus.Accepted,
            ChangeNote = "Customer chấp nhận báo giá",
            SnapshotTotalAmount = quote.TotalAmount,
            CreatedAt = now
        });

        var recipients = await GetShopManagersAsync(
            quote.RepairRequest.ShopId);

        var technicianUserId = await _db.TechnicianProfile
            .Where(t => t.TechnicianId == quote.TechnicianId)
            .Select(t => t.UserId)
            .FirstAsync();

        recipients.Add(technicianUserId);

        var customerName = await _db.CustomerProfile
            .Where(c => c.UserId == userId)
            .Select(c => c.User.FullName)
            .FirstAsync();

        await SetHistoryUserAsync(userId);

        try
        {
            if (!quote.IsSupplemental)
            {
                quote.RepairRequest.Status =
                    (int)RepairRequestStatus.QuoteApproved;
                quote.RepairRequest.UpdatedAt = now;
            }

            var values = QuoteValues(quote);
            values["CustomerName"] = customerName;

            await AddNotificationAsync(
                "QUOTE_ACCEPTED",
                recipients,
                quote.QuoteId,
                values);

            await _db.SaveChangesAsync();
            await tx.CommitAsync();

            return AcceptQuoteResult.Success;
        }
        finally
        {
            await ClearHistoryUserAsync();
        }
    }

    // Customer từ chối báo giá
    public async Task<RejectQuoteResult> RejectQuoteAsync(
        int quoteId, int userId)
    {
        await using var tx = await _db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable);

        var quote = await _db.Quote
            .Include(q => q.RepairRequest)
            .FirstOrDefaultAsync(q =>
                q.QuoteId == quoteId &&
                q.RepairRequest.Customer.UserId == userId);

        if (quote == null)
            return RejectQuoteResult.NotFound;

        if (quote.Status != (int)QuoteStatus.Sent ||
            quote.CustomerResponse.HasValue ||
            quote.RepairRequest.Status !=
                (quote.IsSupplemental
                    ? (int)RepairRequestStatus.Repairing
                    : (int)RepairRequestStatus.Quoted))
            return RejectQuoteResult.InvalidStatus;

        var now = DateTime.UtcNow;

        if (quote.ValidUntil.HasValue &&
            quote.ValidUntil.Value <= now)
            return RejectQuoteResult.Expired;

        quote.Status = (int)QuoteStatus.Rejected;
        quote.CustomerResponse =
            (int)QuoteCustomerResponse.Rejected;
        quote.CustomerResponseAt = now;
        quote.UpdatedAt = now;

        quote.QuoteHistory.Add(new QuoteHistory
        {
            ChangedByUserId = userId,
            OldStatus = (int)QuoteStatus.Sent,
            NewStatus = (int)QuoteStatus.Rejected,
            ChangeNote = "Customer từ chối báo giá",
            SnapshotTotalAmount = quote.TotalAmount,
            CreatedAt = now
        });

        var recipients = await GetShopManagersAsync(
            quote.RepairRequest.ShopId);

        var technicianUserId = await _db.TechnicianProfile
            .Where(t => t.TechnicianId == quote.TechnicianId)
            .Select(t => t.UserId)
            .FirstAsync();

        recipients.Add(technicianUserId);

        var customerName = await _db.CustomerProfile
            .Where(c => c.UserId == userId)
            .Select(c => c.User.FullName)
            .FirstAsync();

        await SetHistoryUserAsync(userId);

        try
        {
            // Cho phép KTV lập báo giá thay thế.
            // Báo cáo khảo sát trước đó vẫn được giữ.
            if (!quote.IsSupplemental)
            {
                quote.RepairRequest.Status =
                    (int)RepairRequestStatus.Inspecting;
                quote.RepairRequest.UpdatedAt = now;
            }

            var values = QuoteValues(quote);
            values["CustomerName"] = customerName;

            await AddNotificationAsync(
                "QUOTE_REJECTED",
                recipients,
                quote.QuoteId,
                values);

            await _db.SaveChangesAsync();
            await tx.CommitAsync();

            return RejectQuoteResult.Success;
        }
        finally
        {
            await ClearHistoryUserAsync();
        }
    }

    // Tạo thông báo từ template có sẵn
    private async Task AddNotificationAsync(
        string templateCode,
        IEnumerable<int> recipients,
        int quoteId,
        IReadOnlyDictionary<string, string> values)
    {
        var receiverIds = recipients.Distinct().ToList();

        if (receiverIds.Count == 0)
            throw new InvalidOperationException(
                "Không có người nhận thông báo.");

        var template = await _db.NotificationTemplate
            .AsNoTracking()
            .FirstOrDefaultAsync(t =>
                t.TemplateCode == templateCode);

        if (template == null)
            throw new InvalidOperationException(
                $"Thiếu NotificationTemplate: {templateCode}");

        var title = template.Title;
        var body = template.BodyTemplate ?? "";

        foreach (var item in values)
        {
            title = title.Replace(
                "{" + item.Key + "}", item.Value);

            body = body.Replace(
                "{" + item.Key + "}", item.Value);
        }

        var now = DateTime.UtcNow;

        var notification = new Notification
        {
            TemplateId = template.NotificationTemplateId,
            Title = title,
            Body = body,
            RefType = (int)NotificationRefType.Quote,
            RefId = quoteId,
            CreatedAt = now
        };

        foreach (var receiverId in receiverIds)
        {
            notification.UserNotification.Add(
                new UserNotification
                {
                    UserId = receiverId,
                    IsRead = false,
                    CreatedAt = now
                });
        }

        _db.Notification.Add(notification);
    }

    // Lấy toàn bộ Owner và Manager hợp lệ của Shop
    private async Task<List<int>> GetShopManagersAsync(int shopId)
    {
        return await _db.ShopMember
            .AsNoTracking()
            .Where(sm =>
                sm.ShopId == shopId &&
                sm.Status == ShopMemberStatus.Active &&
                sm.LeftAt == null &&
                (sm.ShopRole == ShopRole.Owner ||
                 sm.ShopRole == ShopRole.Manager) &&
                sm.Manager.User.Status == 1)
            .Select(sm => sm.Manager.UserId)
            .Distinct()
            .ToListAsync();
    }

    // Chuẩn bị biến cho Notification Template
    private static Dictionary<string, string> QuoteValues(
        Quote quote)
    {
        return new Dictionary<string, string>
        {
            ["QuoteNumber"] = quote.QuoteNumber,
            ["RequestId"] = quote.RepairRequestId.ToString(),
            ["TotalAmount"] = FormatAmount(quote.TotalAmount)
        };
    }

    private static string FormatAmount(decimal amount)
    {
        return amount.ToString(
            "N0",
            System.Globalization.CultureInfo.GetCultureInfo("vi-VN"))
            + " đ";
    }

    private async Task SetHistoryUserAsync(int userId)
    {
        await _db.Database.ExecuteSqlInterpolatedAsync(
            $"EXEC sys.sp_set_session_context @key=N'UserId', @value={userId}");
    }

    private async Task ClearHistoryUserAsync()
    {
        await _db.Database.ExecuteSqlRawAsync(
            "EXEC sys.sp_set_session_context @key=N'UserId', @value=NULL");
    }

    private static CreateQuoteResult Fail(CreateQuoteStatus status)
    {
        return new CreateQuoteResult { Status = status };
    }

    private async Task CaptureSnapshotAsync(
    int quoteId,
    int actorUserId,
    string reason,
    bool customerVisible)
    {
        var quote = await _db.Quote
            .AsNoTracking()
            .SingleAsync(q => q.QuoteId == quoteId);

        var details = await _db.QuoteDetail
            .AsNoTracking()
            .Where(d => d.QuoteId == quoteId)
            .OrderBy(d => d.QuoteDetailId)
            .Select(d => new
            {
                d.ItemType,
                d.ServiceRefId,
                d.RepairItemRefId,
                d.RepairPartRefId,
                d.Description,
                d.Quantity,
                d.UnitPrice,
                d.Amount,
                d.WarrantyDays,
                d.WarrantyTerms,

                name = d.ServiceRef != null
                    ? d.ServiceRef.ServiceName
                    : d.RepairItemRef != null
                        ? d.RepairItemRef.ItemName
                        : d.RepairPartRef != null
                            ? d.RepairPartRef.PartName
                            : null
            })
            .ToListAsync();

        var fees = await _db.RepairRequest
            .Where(r => r.RepairRequestId == quote.RepairRequestId)
            .Select(r => new
            {
                r.TravelFee,
                r.PlatformFee
            })
            .SingleAsync();

        var versionNo = (await _db.QuoteVersions
            .Where(v => v.QuoteId == quoteId)
            .MaxAsync(v => (int?)v.VersionNo) ?? 0) + 1;

        var snapshot = new
        {
            quote.QuoteId,
            quote.QuoteNumber,
            quote.RepairRequestId,
            quote.IsSupplemental,
            quote.Status,
            quote.ValidUntil,
            quote.TotalAmount,

            travelFee = quote.IsSupplemental
                ? 0m
                : fees.TravelFee,

            platformFee = quote.IsSupplemental
                ? 0m
                : fees.PlatformFee,

            details
        };

        _db.QuoteVersions.Add(new QuoteVersion
        {
            QuoteId = quoteId,
            VersionNo = versionNo,
            ActorUserId = actorUserId,
            CustomerVisible = customerVisible,
            Reason = reason,
            CreatedAt = DateTime.UtcNow,
            SnapshotJson = JsonSerializer.Serialize(
                snapshot,
                new JsonSerializerOptions(
                    JsonSerializerDefaults.Web))
        });

        await _db.SaveChangesAsync();
    }

    public async Task<QuoteVersionListResponseDto?> GetVersionsAsync(
        int quoteId, int userId, bool isCustomer, bool isManager,
        bool isTechnician, bool isAdmin, int page, int pageSize)
    {
        var shopIds = Access.Shops(_db, userId).Select(m => m.ShopId);
        var canView = await _db.Quote.AnyAsync(q => q.QuoteId == quoteId &&
            (isAdmin || (isCustomer && q.RepairRequest.Customer.UserId == userId && q.Status != (int)QuoteStatus.Draft)
             || (isManager && shopIds.Contains(q.RepairRequest.ShopId))
             || (isTechnician && q.Technician.UserId == userId)));
        if (!canView) return null;
        (page, pageSize) = Access.Page(page, pageSize);
        var query = _db.QuoteVersions.AsNoTracking()
            .Where(v => v.QuoteId == quoteId && (!isCustomer || v.CustomerVisible));
        var total = await query.CountAsync();
        var rows = await query.OrderByDescending(v => v.VersionNo)
            .Skip((page - 1) * pageSize).Take(pageSize).ToListAsync();
        return new QuoteVersionListResponseDto
        {
            Page = page, PageSize = pageSize, Total = total,
            Items = rows.Select(v => new QuoteVersionResponseDto
            {
                VersionNo = v.VersionNo, CreatedAt = v.CreatedAt,
                Reason = isCustomer ? null : v.Reason,
                ActorUserId = isCustomer ? null : v.ActorUserId,
                Snapshot = JsonSerializer.Deserialize<JsonElement>(v.SnapshotJson)
            }).ToList()
        };
    }

    public async Task<QuoteListResult<ManagerQuoteSummaryDto>> GetManagerQuotesAsync(
        int userId, int shopId, int repairRequestId, int page, int pageSize)
    {
        var permitted = await _db.ShopMember.AsNoTracking().AnyAsync(sm =>
            sm.ShopId == shopId && sm.Manager.UserId == userId &&
            sm.Status == ShopMemberStatus.Active && sm.LeftAt == null &&
            (sm.ShopRole == ShopRole.Owner || sm.ShopRole == ShopRole.Manager));
        if (!permitted) return new QuoteListResult<ManagerQuoteSummaryDto>
        {
            StatusCode = 403
        };
        if (!await _db.RepairRequest.AsNoTracking().AnyAsync(r =>
            r.ShopId == shopId && r.RepairRequestId == repairRequestId)) return new QuoteListResult<ManagerQuoteSummaryDto>
            {
                StatusCode = 404
            };
        var query = _db.Quote.AsNoTracking().Where(q => q.RepairRequestId == repairRequestId);
        var total = await query.CountAsync();
        var data = await query.OrderByDescending(q => q.CreatedAt).ThenByDescending(q => q.QuoteId)
            .Skip((page - 1) * pageSize).Take(pageSize)
            .Select(q => new ManagerQuoteSummaryDto
            {
                QuoteId = q.QuoteId, QuoteNumber = q.QuoteNumber, Status = q.Status,
                TotalAmount = q.TotalAmount, TravelFee = q.IsSupplemental ? 0m : q.RepairRequest.TravelFee,
                PlatformFee = q.IsSupplemental ? 0m : q.RepairRequest.PlatformFee,
                IsSupplemental = q.IsSupplemental, ValidUntil = q.ValidUntil, CreatedAt = q.CreatedAt
            }).ToListAsync();
        return new QuoteListResult<ManagerQuoteSummaryDto>
        {
            StatusCode = 200,
            Total = total,
            Data = data
        };
    }

    public async Task<QuoteListResult<CustomerQuoteSummaryDto>> GetCustomerQuotesAsync(
        int userId, int repairRequestId, int page, int pageSize)
    {
        if (!await _db.RepairRequest.AsNoTracking().AnyAsync(r =>
            r.RepairRequestId == repairRequestId && r.Customer.UserId == userId))
            return new QuoteListResult<CustomerQuoteSummaryDto>
            {
                StatusCode = 404,
                Message = "Không tìm thấy yêu cầu sửa chữa."
            };
        var query = _db.Quote.AsNoTracking().Where(q => q.RepairRequestId == repairRequestId &&
            q.Status != (int)QuoteStatus.Draft);
        var total = await query.CountAsync();
        var data = await query.OrderByDescending(q => q.CreatedAt).ThenByDescending(q => q.QuoteId)
            .Skip((page - 1) * pageSize).Take(pageSize)
            .Select(q => new CustomerQuoteSummaryDto
            {
                QuoteId = q.QuoteId, RepairRequestId = q.RepairRequestId, QuoteNumber = q.QuoteNumber,
                TotalAmount = q.TotalAmount, TravelFee = q.IsSupplemental ? 0m : q.RepairRequest.TravelFee,
                PlatformFee = q.IsSupplemental ? 0m : q.RepairRequest.PlatformFee,
                Status = q.Status, IsSupplemental = q.IsSupplemental, ValidUntil = q.ValidUntil,
                CustomerResponse = q.CustomerResponse, CreatedAt = q.CreatedAt
            }).ToListAsync();
        return new QuoteListResult<CustomerQuoteSummaryDto>
        {
            StatusCode = 200,
            Total = total,
            Data = data
        };
    }
}
