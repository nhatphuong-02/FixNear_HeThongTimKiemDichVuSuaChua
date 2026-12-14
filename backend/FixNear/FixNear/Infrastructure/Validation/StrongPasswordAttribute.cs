using System.ComponentModel.DataAnnotations;

namespace FixNear.Infrastructure.Validation;

/// <summary>Chỉ áp dụng khi tạo hoặc đặt mật khẩu mới; đăng nhập vẫn xác thực tài khoản cũ.</summary>
public sealed class StrongPasswordAttribute : ValidationAttribute
{
    public StrongPasswordAttribute() : base("Mật khẩu cần 8–128 ký tự, chữ hoa, chữ thường, chữ số và ký tự đặc biệt; không chứa khoảng trắng.") { }
    public override bool IsValid(object? value)
    {
        if (value is not string text || text.Length is < 8 or > 128) return false;
        return !text.Any(char.IsWhiteSpace) && !text.Any(char.IsControl) &&
            text.Any(char.IsUpper) && text.Any(char.IsLower) && text.Any(char.IsDigit) &&
            text.Any(c => !char.IsLetterOrDigit(c) && !char.IsWhiteSpace(c) && !char.IsControl(c));
    }
}
