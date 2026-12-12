using System.Text.RegularExpressions;

namespace FixNear.Helpers;

/// <summary>Định dạng nội dung sự kiện hệ thống ở Web, không thay đổi dữ liệu lưu.</summary>
public static class WebDisplay
{
    public static string HistoryText(string? value)
    {
        if (string.IsNullOrWhiteSpace(value)) return "Chưa có ghi chú";
        return Regex.Replace(value, @"\s*#\d+\b", "")
            .Replace("Manager gửi báo giá", "Quản lý gửi báo giá")
            .Replace("Customer chấp nhận báo giá", "Khách hàng chấp nhận báo giá")
            .Replace("Customer từ chối báo giá", "Khách hàng từ chối báo giá")
            .Replace("Created", "Tạo báo giá ban đầu")
            .Replace("Baseline before first V7 edit", "Lưu phiên bản trước lần chỉnh sửa đầu tiên")
            .Replace("Sent to customer", "Gửi báo giá cho khách hàng");
    }
}
