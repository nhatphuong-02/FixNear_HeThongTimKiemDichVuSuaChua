namespace FixNear.Domain.Models.Billing;

public sealed class PlatformFeeSetting
{
    public int Id {get;set;}
    public decimal Amount {get;set;}
    public int UpdatedByUserId {get;set;}
    public DateTime UpdatedAt {get;set;}
}
