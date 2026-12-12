using FixNear.Domain.Models.Customers;
using System;
using System.Collections.Generic;

namespace FixNear.Domain.Models.Warranties;

public partial class WarrantyRequest
{
    public int WarrantyRequestId { get; set; }

    public int WarrantyId { get; set; }

    public int CustomerId { get; set; }

    public int? TechnicianId { get; set; }

    public string IssueDescription { get; set; } = null!;

    // Null chỉ dành cho hồ sơ cũ trước V13; 1 tại nhà, 2 tại cửa hàng.
    public int? RepairMethod { get; set; }

    public int? AddressId { get; set; }

    public bool? InspectionCovered { get; set; }

    public string? InspectionNote { get; set; }

    public DateTime? InspectedAt { get; set; }

    public bool? CustomerAccepted { get; set; }

    public string? CustomerFeedback { get; set; }

    public DateTime? CustomerRespondedAt { get; set; }

    public int Status { get; set; }

    public DateTime CreatedAt { get; set; }

    public DateTime? UpdatedAt { get; set; }

    public virtual CustomerProfile Customer { get; set; } = null!;

    public virtual Warranty Warranty { get; set; } = null!;

    public virtual ICollection<WarrantyHistory> WarrantyHistory { get; set; } = new List<WarrantyHistory>();
}
