using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Technicians.DTOs;

public sealed class UpdateTechnicianPersonalInfoRequestDto
{
    [Required(ErrorMessage = "Họ và tên không được để trống.")]
    [StringLength(
        200,
        MinimumLength = 2,
        ErrorMessage = "Họ và tên phải từ 2 đến 200 ký tự."
    )]
    public string FullName { get; set; } = string.Empty;

    public DateOnly? DateOfBirth { get; set; }

    public bool? Gender { get; set; }
}