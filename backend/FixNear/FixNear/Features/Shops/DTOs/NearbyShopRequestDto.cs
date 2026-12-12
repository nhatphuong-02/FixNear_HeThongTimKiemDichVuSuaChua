using System.ComponentModel.DataAnnotations;

namespace FixNear.Features.Shops.DTOs
{
    public class NearbyShopRequestDto
    {
        // Cấu hình phạm vi tìm kiếm cửa hàng.
        // Dùng chung cho Controller và Service để tránh
        // không đồng nhất giới hạn bán kính.
        public const double MinRadiusKm = 0.1;
        public const double MaxRadiusKm = 100;
        public const double DefaultRadiusKm = 20;

        // Vĩ độ vị trí khách hàng.
        [Range(-90, 90)]
        public double Latitude { get; set; }

        // Kinh độ vị trí khách hàng.
        [Range(-180, 180)]
        public double Longitude { get; set; }

        // Bán kính tìm kiếm tính theo kilomet.
        [Range(MinRadiusKm, MaxRadiusKm)]
        public double RadiusKm { get; set; } = DefaultRadiusKm;
    }
}