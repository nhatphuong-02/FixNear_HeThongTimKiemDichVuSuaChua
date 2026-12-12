using FixNear.Features.ServiceCatalog.DTOs;

namespace FixNear.Web.ViewModels;

// Dữ liệu tìm kiếm và phân trang của danh mục dịch vụ.
public sealed record ServiceSearchViewModel(
    IReadOnlyList<ServiceResponseDto> Services,
    IReadOnlyList<ServiceCategoryResponseDto> Categories,
    string? Keyword,
    int? CategoryId,
    int Page,
    int TotalPages,
    int Total);
