using System.ComponentModel.DataAnnotations;

namespace FixNear.Web.ViewModels;

public sealed class ManagerProfileEditInput
{
    [Required, StringLength(200, MinimumLength = 3)]
    public string FullName { get; set; } = "";
    public DateOnly? DateOfBirth { get; set; }
    public int? Gender { get; set; }
}
