namespace FixNear.Features.Manager.DTOs;

public class ManagerActionResult
{
    public int StatusCode { get; set; }

    public string Message { get; set; } = null!;

    public object? Data { get; set; } = null;
}
