using FixNear.Features.ServiceCatalog.DTOs;

namespace FixNear.Web.ViewModels;

// Dữ liệu riêng của trang chẩn đoán, không phụ thuộc vào phân trang dịch vụ.
public sealed record ServiceDiagnosisViewModel(
    IReadOnlyList<ServiceCategoryResponseDto> Categories)
{
    public string? Query { get; init; }
    public int? CategoryId { get; init; }
    public bool UseAi { get; init; }
    public ServiceSuggestionResponseDto? Result { get; init; }
    public string? ValidationMessage { get; init; }
}
