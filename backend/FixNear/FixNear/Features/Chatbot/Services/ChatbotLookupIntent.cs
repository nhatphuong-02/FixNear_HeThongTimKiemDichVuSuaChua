using System.Globalization;
using System.Text;
using System.Text.RegularExpressions;

namespace FixNear.Features.Chatbot.Services;

// Nhận diện ý định tra cứu tại BE. Không dùng ID do AI tự suy đoán.
internal static class ChatbotLookupIntent
{
    private static readonly string[] Supported =
    {
        "repairs", "schedules", "quotes", "invoices",
        "warranties", "warrantyRequests", "warrantySchedules",
        "tasks", "revenue", "settlements", "partnerRequests", "complaints",
        "proposals", "shifts", "availableTechnicians", "shops", "travelFees",
        "platformFee", "policies", "assignments", "repairItems", "repairParts", "activity"
    };

    internal static string? Resolve(string? requested, string message, int? lookupId, int role)
    {
        var mode = requested?.Trim();
        if (!string.IsNullOrEmpty(mode) && !mode.Equals("auto", StringComparison.OrdinalIgnoreCase))
        {
            if (mode.Equals("none", StringComparison.OrdinalIgnoreCase))
            {
                if (lookupId.HasValue) throw new ArgumentException("lookupId cần loại hồ sơ.");
                return null;
            }

            return Supported.FirstOrDefault(s => s.Equals(mode, StringComparison.OrdinalIgnoreCase))
                ?? throw new ArgumentException("Loại tra cứu không hợp lệ.");
        }

        var text = Normalize(message);
        // Chỉ nhận diện câu hỏi có dấu hiệu muốn tra cứu, không nhầm mọi câu hỏi tư vấn.
        var wantsLookup = Regex.IsMatch(text,
            @"\b(xem|tra cuu|kiem tra|danh sach|lich su|cua (toi|minh|em)|bao nhieu|con han|het han|trang thai|tien do|den dau|khi nao|luc may|da thanh toan|chua thanh toan)\b")
            || lookupId.HasValue || ExtractId(message).HasValue;
        string? type = null;
        // Chỉ nhận diện các nhóm nghiệp vụ mở rộng đối với tài khoản vận hành.
        if (role != 1)
        {
            if (text.Contains("doanh thu")) type = "revenue";
            else if (text.Contains("doi soat")) type = "settlements";
            else if (text.Contains("phi nen tang")) type = "platformFee";
            else if (text.Contains("phi di chuyen")) type = "travelFees";
            else if (text.Contains("chinh sach bao hanh")) type = "policies";
            else if (text.Contains("khieu nai")) type = "complaints";
            else if (text.Contains("de xuat danh muc") || text.Contains("de xuat linh kien") || text.Contains("de xuat dich vu")) type = "proposals";
            else if (text.Contains("xac minh") || text.Contains("nhuong quyen") || text.Contains("chuyen nhuong") || text.Contains("dong cua hang") || text.Contains("ho so doi tac")) type = "partnerRequests";
            else if (text.Contains("trong lich") || text.Contains("ranh lich") || text.Contains("ky thuat vien ranh")) type = "availableTechnicians";
            else if (text.Contains("ca lam") || text.Contains("lich lam viec")) type = "shifts";
            else if (text.Contains("cong viec") || text.Contains("cho xu ly") || text.Contains("tong quan") || text.Contains("thong ke don")) type = "tasks";
            else if (text.Contains("phan cong")) type = role == 3 ? "assignments" : "tasks";
            else if (text.Contains("nhat ky hoat dong")) type = "activity";
            else if (wantsLookup && text.Contains("linh kien")) type = "repairParts";
            else if (wantsLookup && text.Contains("hang muc")) type = "repairItems";

        }
        if (type == null && wantsLookup)
        {
            if (text.Contains("lich bao hanh")) type = "warrantySchedules";
            else if (text.Contains("yeu cau bao hanh") || text.Contains("ho so bao hanh")) type = "warrantyRequests";
            else if (text.Contains("phieu bao hanh") || text.Contains("bao hanh")) type = "warranties";
            else if (text.Contains("lich hen") || text.Contains("lich sua") || text.Contains("lich cua") || text.Contains("ky thuat vien den")) type = "schedules";
            else if (text.Contains("bao gia")) type = "quotes";
            else if (text.Contains("hoa don") || text.Contains("thanh toan")) type = "invoices";
            else if (text.Contains("don sua") || text.Contains("yeu cau sua") || text.Contains("don hang") || text.Contains("don cua") || Regex.IsMatch(text, @"\bdon\s+(?:#|id|nay|do)")) type = "repairs";
        }
        if (type == null && role != 1 && wantsLookup && text.Contains("cua hang")) type = "shops";
        if (lookupId.HasValue && type == null) throw new ArgumentException("Hãy chọn loại hồ sơ cần tra cứu.");
        return type;
    }

    // Chỉ chấp nhận #123 hoặc ID 123; không lấy số tiền/ngày tháng làm ID.
    internal static int? ExtractId(string message)
    {
        var match = Regex.Match(message, @"(?:#|\b[iI][dD]\s*[:=]?\s*)([0-9]{1,10})(?![0-9])");
        if (!match.Success) return null;
        if (!int.TryParse(match.Groups[1].Value, out var id) || id <= 0)
            throw new ArgumentException("ID hồ sơ không hợp lệ.");
        return id;
    }

    // Câu nối tiếp ngắn chỉ dùng ngữ cảnh nếu lượt ngay trước là tra cứu.
    // Không đoán ID khi trước đó có nhiều hồ sơ.
    internal static bool IsFollowUp(string message) => Regex.IsMatch(Normalize(message).Trim(),
        @"^(?:(?:vay |the |con )?(?:con han|het han|da thanh toan|chua thanh toan|bao nhieu tien|tien do|trang thai|chi tiet|luc may|khi nao|ngay nao)(?: khong| roi| chua| the)?[?.! ]*|(?:#|id\s*[:=]?\s*)[0-9]+[?.! ]*)$");

    internal static string Normalize(string text)
    {
        var builder = new StringBuilder();
        foreach (var c in text.ToLowerInvariant().Normalize(NormalizationForm.FormD))
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark)
                builder.Append(c == 'đ' ? 'd' : c);
        }
        return builder.ToString().Normalize(NormalizationForm.FormC);
    }
}
