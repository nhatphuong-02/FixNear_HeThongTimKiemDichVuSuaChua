using FixNear.Features.Quotes.DTOs;

namespace FixNear.Web.ViewModels;

public sealed record TechnicianPriceChoice(int Type, int Id, string Name, decimal Price);
public sealed record TechnicianPartChoice(int Id, string Name, decimal Remaining);

public sealed class TechnicianWorkPage
{
    public int ShopId { get; set; }
    public List<int> ObservedStatuses { get; set; } = [];
    public int RequestId { get; set; }
    public int AssignmentId { get; set; }
    public string Operation { get; set; } = "";
    public string Title { get; set; } = "";
    public string Shop { get; set; } = "";
    public string Customer { get; set; } = "";
    public string? Description { get; set; }
    public int Status { get; set; }
    public int AssignmentStatus { get; set; }
    public bool CanSave { get; set; }
    public bool HasSurvey { get; set; }
    public bool CanCreateQuote { get; set; }
    public DateTime? SurveyCreatedAt { get; set; }
    public DateTime? SurveyUpdatedAt { get; set; }
    public string? Diagnosis { get; set; }
    public string? Recommendation { get; set; }
    public string? Result { get; set; }
    public string? WorkDescription { get; set; }
    public string? Reason { get; set; }
    public int PartId { get; set; }
    public decimal Quantity { get; set; } = 1;
    public string? Note { get; set; }
    public DateTime? ValidUntil { get; set; }
    public List<CreateQuoteDetailDto> Details { get; set; } = [];
    public List<TechnicianPriceChoice> Prices { get; set; } = [];
    public List<TechnicianPartChoice> Parts { get; set; } = [];
    public List<string> Services { get; set; } = [];
}

// Model nhận dữ liệu từ form, không bind các thuộc tính hiển thị hoặc quyền.
public sealed class TechnicianWorkInput
{
    public int RequestId { get; set; }
    public int AssignmentId { get; set; }
    public string Operation { get; set; } = "";
    public string? Diagnosis { get; set; }
    public string? Recommendation { get; set; }
    public string? Result { get; set; }
    public string? WorkDescription { get; set; }
    public string? Reason { get; set; }
    public int PartId { get; set; }
    public decimal Quantity { get; set; } = 1;
    public string? Note { get; set; }
    public DateTime? ValidUntil { get; set; }
    public List<CreateQuoteDetailDto> Details { get; set; } = [];
}
