namespace FixNear.Web.ViewModels;
public sealed record LedgerRow(int Id,int RequestId,string Shop,string Title,string Summary,string Status,DateTime Created,decimal? Amount=null) { public LedgerRow():this(0,0,"","","","",default,null){} public string Services {get;init;}=""; }
public sealed record LedgerPage(string Kind,string Title,int Role,string? Keyword,string? Status,int? RequestId,int Page,int Pages,int Total,IReadOnlyList<LedgerRow> Rows,IReadOnlyList<string> Statuses);
public sealed record LedgerLine(string Name,decimal Quantity,decimal Price,decimal Amount);
public sealed record LedgerNote(string Title,string? Text,DateTime? Date=null);
public sealed record LedgerDetail(string Kind,LedgerRow Row,int Role)
{
    public List<LedgerLine> Lines {get;init;}=[];
    public List<LedgerNote> Notes {get;init;}=[];
    public List<string> ImageUrls {get;init;}=[];
    public List<LedgerRow> Related {get;init;}=[];
    public int? InvoiceId {get;init;}
    public int ShopId {get;init;}
    public int? QuoteId {get;init;}
    public bool CanPay {get;init;}
    public bool CanConfirm {get;init;}
    public bool CanAccept {get;init;}
    public bool CanIssue {get;init;}
    public bool CanReply {get;init;}
    public bool CanTransfer {get;init;}
}
public sealed record ReviewTarget(int Id,string Name);
public sealed record ReviewForm(int RequestId,string Shop,string Services,bool ShopAvailable,bool TechnicianAvailable,IReadOnlyList<ReviewTarget> Technicians);
