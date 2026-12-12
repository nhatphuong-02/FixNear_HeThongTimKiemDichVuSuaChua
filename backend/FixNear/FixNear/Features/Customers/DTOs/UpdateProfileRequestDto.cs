using FixNear.Domain.Enums;
using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Customers.DTOs
{
    public class UpdateProfileRequestDto
    {
        [Required(ErrorMessage = "Họ tên không được để trống")]
        [MinLength(3, ErrorMessage = "Họ tên phải có ít nhất 3 ký tự")]
        [MaxLength(200)]
        public string FullName { get; set; } = null!;

        public DateOnly? DateOfBirth { get; set; }

        [EnumDataType(typeof(Gender))]
        public Gender? Gender { get; set; }

        // Legacy AvatarUrl input is intentionally ignored. Upload using /api/profile/avatar.
    }
}
