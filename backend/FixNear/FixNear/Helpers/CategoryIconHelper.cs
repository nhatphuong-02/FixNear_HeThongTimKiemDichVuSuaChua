
namespace FixNear.Helpers
{
    public static class CategoryIconHelper
    {
        public static string GetIcon(string? categoryName)
        {
            return categoryName?.Trim().ToLowerInvariant() switch
            {
                "điện" => "bi bi-lightning-charge-fill",

                "điện thoại" => "bi bi-phone",

                "nước" => "bi bi-droplet-fill",

                "điện lạnh" => "bi bi-snow",

                "máy tính" => "bi bi-laptop",

                "gia dụng" => "bi bi-house-gear",

                "điện tử" => "bi bi-cpu",

                _ => "bi bi-tools"
            };
        }
    }
}
