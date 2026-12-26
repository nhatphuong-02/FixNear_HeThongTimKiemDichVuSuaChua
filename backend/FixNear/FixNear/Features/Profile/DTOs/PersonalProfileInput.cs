using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Profile.DTOs;

// Chỉ các thuộc tính cá nhân. Email/SĐT đi qua luồng bảo mật và OTP riêng.
public sealed class PersonalProfileInput
{
    [Required, StringLength(200, MinimumLength = 3)]
    public string FullName { get; set; } = string.Empty;
    public DateOnly? DateOfBirth { get; set; }
    [Range(0, 1)]
    public int? Gender { get; set; }
}
