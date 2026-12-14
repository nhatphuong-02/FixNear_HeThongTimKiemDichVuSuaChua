namespace FixNear.Features.Shops.DTOs
{
    public class TechnicianInvitationResponseDto
    {
        public int InvitationId { get; set; }

        public int ShopId { get; set; }

        public int? TechnicianId { get; set; }

        public string Email { get; set; } = null!;

        public string? TechnicianName { get; set; }

        public string InvitedByName { get; set; } = null!;

        public int Status { get; set; }

        // Nhãn UI từ cùng enum dùng cho nghiệp vụ; giữ Status để các client cũ tương thích.
        public string StatusName => ((FixNear.Domain.Enums.TechnicianShopInvitationStatus)Status) switch
        {
            FixNear.Domain.Enums.TechnicianShopInvitationStatus.Pending => "Chờ phản hồi",
            FixNear.Domain.Enums.TechnicianShopInvitationStatus.Accepted => "Đã chấp nhận",
            FixNear.Domain.Enums.TechnicianShopInvitationStatus.Rejected => "Đã từ chối",
            FixNear.Domain.Enums.TechnicianShopInvitationStatus.Expired => "Đã hết hạn",
            FixNear.Domain.Enums.TechnicianShopInvitationStatus.Cancelled => "Đã hủy",
            _ => "Đang cập nhật"
        };

        public DateTime ExpiresAt { get; set; }

        public DateTime? RespondedAt { get; set; }

        public DateTime CreatedAt { get; set; }
    }
}
