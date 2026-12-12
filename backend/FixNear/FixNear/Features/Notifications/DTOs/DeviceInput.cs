using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Notifications.DTOs;

public class DeviceInput
{
    [Required,StringLength(4096)]
    public string Token { get; set; } = null!;

    [Required,StringLength(20)]
    public string Platform { get; set; } = null!;
}
