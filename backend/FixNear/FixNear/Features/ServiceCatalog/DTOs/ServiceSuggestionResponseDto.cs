namespace FixNear.Features.ServiceCatalog.DTOs;

public sealed class ServiceSuggestionResponseDto
{
    public string Source { get; set; } = "rules";

    public bool NeedInspection { get; set; } = true;

    public string Message { get; set; } = string.Empty;

    public List<ServiceSuggestionDto> Suggestions { get; set; } = new();
}
