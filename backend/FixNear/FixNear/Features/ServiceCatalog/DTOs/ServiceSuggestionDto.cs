namespace FixNear.Features.ServiceCatalog.DTOs;

public sealed class ServiceSuggestionDto
{
    public int ServiceId { get; set; }

    public int CategoryId { get; set; }

    public string ServiceName { get; set; } = string.Empty;

    public string CategoryName { get; set; } = string.Empty;

    public string? Description { get; set; }

    public string Reason { get; set; } = string.Empty;

    public int MatchingShopCount { get; set; }
}
