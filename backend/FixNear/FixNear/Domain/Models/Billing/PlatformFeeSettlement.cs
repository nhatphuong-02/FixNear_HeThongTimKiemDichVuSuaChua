namespace FixNear.Domain.Models.Billing;

public sealed class PlatformFeeSettlement
{
    public int InvoiceId {get;set;}
    public decimal Amount {get;set;}
    public string Reference {get;set;} = "";
    public int ConfirmedByUserId {get;set;}
    public DateTime ConfirmedAt {get;set;}
}
