namespace FixNear.Features.Warranties.DTOs;

// Kết quả nghiệp vụ độc lập với MVC; giữ nguyên hình dạng JSON của API cũ.
public sealed class WarrantyResult
{
    public int StatusCode { get; set; }

    public object Body { get; set; } = null!;
}
