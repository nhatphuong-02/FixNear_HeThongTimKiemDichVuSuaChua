namespace FixNear.Features.Technicians.DTOs;

public sealed record TechnicianUsedPart(
    int RepairPartUsageId, int RepairRequestId, int RepairPartId,
    string PartName, string PartCode, string? Unit, decimal Quantity,
    decimal UnitPriceAtUsage, decimal Amount, string? Note, DateTime CreatedAt);

public sealed record TechnicianApprovedPart(
    int RepairPartId, string PartName, string PartCode, string? Unit,
    bool IsActive, decimal ApprovedQuantity, decimal UsedQuantity,
    decimal RemainingQuantity, decimal? UnitPrice, bool HasPriceConflict, bool CanRecord);

public sealed record TechnicianPartsSnapshot(
    string Message, IReadOnlyList<TechnicianUsedPart> Data,
    IReadOnlyList<TechnicianApprovedPart> ApprovedParts, decimal TotalUsedAmount);
