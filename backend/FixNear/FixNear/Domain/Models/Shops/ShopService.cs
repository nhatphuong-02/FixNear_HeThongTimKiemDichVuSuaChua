using FixNear.Domain.Models.ServiceCatalog;
using System;
using System.Collections.Generic;

namespace FixNear.Domain.Models.Shops;

public partial class ShopService
{
    public int ShopServiceId { get; set; }

    public int ShopId { get; set; }

    public int WarrantyDays { get; set; }
    public string? WarrantyTerms { get; set; }

    public int ServiceId { get; set; }

    public string? Description { get; set; }

    public bool IsActive { get; set; }

    public DateTime CreatedAt { get; set; }

    public virtual Service Service { get; set; } = null!;

    public virtual ICollection<ServicePrice> ServicePrice { get; set; }
    = new List<ServicePrice>();

    public virtual Shop Shop { get; set; } = null!;
}
