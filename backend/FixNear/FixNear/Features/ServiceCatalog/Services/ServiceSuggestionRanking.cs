using System.Globalization;
using System.Text;
using System.Text.RegularExpressions;
using FixNear.Features.ServiceCatalog.DTOs;

namespace FixNear.Features.ServiceCatalog.Services;

internal static class ServiceSuggestionRanking
{
    // Nhóm triệu chứng dựa trên danh mục seed hiện tại: Điện thoại, Điện, Nước.
    // So khớp tên dịch vụ thay vì hard-code ID; dịch vụ mới vẫn được tìm bằng từ khóa.
    private static readonly (string[] Symptoms, string[] Services, string Category)[] Rules =
    {
        (new[] { "vao nuoc", "roi xuong nuoc", "ngam nuoc", "uot may" }, new[] { "dien thoai vao nuoc" }, "dien thoai"),
        (new[] { "khong len nguon", "mat nguon", "khong khoi dong", "sap nguon", "treo may", "khong bat duoc" }, new[] { "chan doan loi dien thoai" }, "dien thoai"),
        (new[] { "khong vao pin", "khong nhan sac", "sac khong vao", "cong sac", "khong sac duoc", "sac chap chon" }, new[] { "cong sac dien thoai" }, "dien thoai"),
        (new[] { "chai pin", "pin phu", "hao pin", "tut pin", "het pin nhanh", "thay pin" }, new[] { "thay pin" }, "dien thoai"),
        (new[] { "soc man hinh", "man hinh bi soc", "vo man hinh", "nut man hinh", "liet cam ung", "man hinh den", "thay man hinh" }, new[] { "thay man hinh" }, "dien thoai"),
        (new[] { "mat tieng", "loa re", "hong loa", "micro", "khong nghe duoc" }, new[] { "loa va micro" }, "dien thoai"),
        (new[] { "chap dien", "chay dien", "ro dien", "nhay aptomat", "mat dien" }, new[] { "chap dien", "aptomat", "duong day dien" }, "dien"),
        (new[] { "o cam", "phich cam" }, new[] { "o cam dien" }, "dien"),
        (new[] { "cong tac" }, new[] { "cong tac dien" }, "dien"),
        (new[] { "den khong sang", "bong den", "den chieu sang" }, new[] { "den chieu sang" }, "dien"),
        (new[] { "cau dao", "aptomat" }, new[] { "aptomat va cau dao" }, "dien"),
        (new[] { "ro ri", "ri nuoc", "vo ong", "ong nuoc bi be", "ong nuoc bi ro" }, new[] { "ro ri duong ong", "thay ong nuoc" }, "nuoc"),
        (new[] { "tac ong", "tac nuoc", "nghet ong", "thoat nuoc cham" }, new[] { "thong tac duong ong" }, "nuoc"),
        (new[] { "voi nuoc", "voi bi ri" }, new[] { "thay voi nuoc" }, "nuoc"),
        (new[] { "van khoa" }, new[] { "van khoa nuoc" }, "nuoc"),
        (new[] { "bon cau", "toilet" }, new[] { "sua bon cau" }, "nuoc"),
        (new[] { "chau rua", "xi phong", "bon rua" }, new[] { "chau rua va xi phong" }, "nuoc")
    };

    private static readonly HashSet<string> StopWords = new(StringComparer.Ordinal)
    { "toi", "minh", "can", "bi", "da", "dang", "rat", "qua", "cho", "cua", "va", "mot", "co", "the", "duoc", "khong", "kiem", "tra", "sua", "dien", "thoai", "nuoc", "may", "thay", "loi" };

    internal static string Normalize(string? value)
    {
        var builder = new StringBuilder();
        foreach (var c in (value ?? string.Empty).ToLowerInvariant().Normalize(NormalizationForm.FormD))
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) == UnicodeCategory.NonSpacingMark) continue;
            builder.Append(c == 'đ' ? 'd' : char.IsLetterOrDigit(c) ? c : ' ');
        }
        return Regex.Replace(builder.ToString(), @"\s+", " ").Trim();
    }

    private static bool ContainsPhrase(string text, string phrase) =>
        (" " + text + " ").Contains(" " + phrase + " ", StringComparison.Ordinal);

    internal static int Score(string query, ServiceSuggestionDto service)
    {
        var name = Normalize(service.ServiceName);
        var category = Normalize(service.CategoryName);
        var description = Normalize(service.Description);
        // Không gợi ý sửa điện dân dụng chỉ vì câu tìm kiếm có từ "điện thoại".
        var phone = ContainsPhrase(query, "dien thoai") || ContainsPhrase(query, "iphone") || ContainsPhrase(query, "android");
        if (phone && (category is "dien" or "nuoc")) return 0;
        // Danh mục V8 chưa có laptop; không gán nhầm triệu chứng laptop sang điện thoại.
        if (!phone && (ContainsPhrase(query, "laptop") || ContainsPhrase(query, "may tinh")) &&
            (category is "dien thoai" or "dien" or "nuoc")) return 0;
        if (ContainsPhrase(query, "iphone") && ContainsPhrase(name, "android")) return 0;
        if (ContainsPhrase(query, "android") && ContainsPhrase(name, "iphone")) return 0;
        int score = name == query ? 100 : ContainsPhrase(name, query) ? 55 : 0;
        foreach (var token in query.Split(' ', StringSplitOptions.RemoveEmptyEntries).Distinct())
        {
            if (token.Length < 2 || StopWords.Contains(token)) continue;
            if (ContainsPhrase(name, token)) score += 8;
            else if (ContainsPhrase(description, token)) score += 2;
        }
        foreach (var rule in Rules)
            if (category == rule.Category && rule.Symptoms.Any(s => ContainsPhrase(query, s)) &&
                rule.Services.Any(s => ContainsPhrase(name, s))) score += 65;
        // Danh mục được nhập trực tiếp cũng là một truy vấn hợp lệ.
        if (query == category) score += 20;
        return score;
    }
}
