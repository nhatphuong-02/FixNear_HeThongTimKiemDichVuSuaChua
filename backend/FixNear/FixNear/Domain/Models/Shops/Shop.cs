using FixNear.Domain.Models.Billing;
using FixNear.Domain.Models.Locations;
using FixNear.Domain.Models.Managers;
using FixNear.Domain.Models.Repairs;
using FixNear.Domain.Models.Reviews;
using FixNear.Domain.Models.Technicians;
using System;
using System.Collections.Generic;

namespace FixNear.Domain.Models.Shops;

public partial class Shop
{
    public int ShopId { get; set; }

    public decimal TravelFee { get; set; }

    public int ManagerId { get; set; }

    public int AddressId { get; set; }

    public string ShopName { get; set; } = null!;

    public string? Description { get; set; }

    public string? Phone { get; set; }

    public string? Email { get; set; }

    public string? LogoUrl { get; set; }

    public string? TaxCode { get; set; }

    public string? BankBin { get; set; }
    public string? BankAccountNo { get; set; }
    public string? BankAccountName { get; set; }

    public decimal RatingAverage { get; set; }

    public int Status { get; set; }

    public bool IsVerified { get; set; }

    public DateTime CreatedAt { get; set; }

    public DateTime? UpdatedAt { get; set; }

    public virtual Address Address { get; set; } = null!;

    public virtual ICollection<Invoice> Invoice { get; set; } = new List<Invoice>();

    public virtual ManagerProfile Manager { get; set; } = null!;

    public virtual ICollection<RepairRequest> RepairRequest { get; set; } = new List<RepairRequest>();

    public virtual ICollection<Review> Review { get; set; } = new List<Review>();

    public virtual ICollection<ShopImage> ShopImage { get; set; } = new List<ShopImage>();

    public virtual ICollection<ShopService> ShopService { get; set; } = new List<ShopService>();

    public virtual ICollection<ShopMember> ShopMembers { get; set; } = new List<ShopMember>();

    public virtual ICollection<TechnicianShop> TechnicianShop { get; set; } = new List<TechnicianShop>();
    public virtual ICollection<ShopRepairItem> ShopRepairItems { get; set; } = new List<ShopRepairItem>();
    public virtual ICollection<ShopRepairPart> ShopRepairParts { get; set; } = new List<ShopRepairPart>();
}
