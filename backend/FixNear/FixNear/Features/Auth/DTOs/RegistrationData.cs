using FixNear.Domain.Enums;

namespace FixNear.Features.Auth.DTOs;

internal sealed class RegistrationData
{
    // Loại tài khoản
    public AccountRegistrationType RegistrationType { get; set; }

    // Thông tin User chung
    public string FullName { get; set; } = null!;

    public string Email { get; set; } = null!;

    public string? Phone { get; set; }

    public DateOnly? DateOfBirth { get; set; }

    public bool? Gender { get; set; }

    public string PasswordHash { get; set; } = null!;

    // Thông tin địa chỉ - Customer và Shop
    public int? ProvinceId { get; set; }

    public int? WardId { get; set; }

    public string? AddressLine { get; set; }

    public string? RecipientName { get; set; }

    public string? RecipientPhone { get; set; }

    // Thông tin Shop
    public string? ShopName { get; set; }

    public string? Description { get; set; }

    public string? ShopPhone { get; set; }

    public string? ShopEmail { get; set; }

    public string? TaxCode { get; set; }

    // Thông tin Technician
    public int? ExperienceYears { get; set; }

    public string? Introduction { get; set; }

    public List<int> ServiceIds { get; set; } = new List<int>();
}
