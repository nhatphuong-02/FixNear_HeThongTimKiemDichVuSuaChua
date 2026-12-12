namespace FixNear.Web.ViewModels;

public sealed record ScheduleShopChoice(int Id, string Name);

public sealed record ScheduleRow(
    int RepairRequestId,
    int ShopId,
    string ShopName,
    string CustomerName,
    string TechnicianName,
    string? Description,
    DateTime StartTime,
    DateTime EndTime,
    int Status,
    bool IsCurrent,
    DateTime? CustomerConfirmedAt,
    List<string> Services,
    int? WarrantyRequestId = null,
    int? WarrantyScheduleId = null,
    int TechnicianId = 0)
{
    // Không đánh đồng khóa lịch bảo hành với khóa lịch sửa chữa.
    public bool IsWarranty => WarrantyScheduleId.HasValue;
    public string Type => IsWarranty ? "warranty" : "repair";

    public string StatusName => IsCurrent && CustomerConfirmedAt == null && (Status is 1 or 2)
        ? "Chờ khách xác nhận"
        : Status switch
        {
            1 => "Đã lên lịch",
            2 => "Đã đổi lịch",
            3 => "Đã hoàn thành",
            4 => "Đã hủy",
            _ => "Khác"
        };
}

public sealed record SchedulePage(
    int Role,
    DateOnly From,
    DateOnly To,
    int? ShopId,
    bool History,
    int Page,
    int Pages,
    int Total,
    IReadOnlyList<ScheduleShopChoice> Shops,
    IReadOnlyList<ScheduleRow> Rows);
