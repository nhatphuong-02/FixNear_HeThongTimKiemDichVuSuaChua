using FixNear.Features.Customers.DTOs;
using FixNear.Features.Quotes.DTOs;
namespace FixNear.Web.ViewModels;
public sealed record RecordRow(int Id, int RequestId, string Shop, string Title, int Status, DateTime Created, decimal? Amount);
public sealed record RecordsPage(bool Quotes, int Role, string? Keyword, int? Status, int? RequestId, int Page, int Pages, int Total, IReadOnlyList<RecordRow> Rows, bool History = false, int? ShopId = null);
public sealed record RequestDetail(int Id, int ShopId, string Shop, string Customer, string? Description, int Status, int Method, DateOnly? Date, TimeOnly? From, TimeOnly? To, DateTime Created, List<string> Services, List<RequestAssignment> Assignments, List<RequestHistory> History, List<RequestSchedule> Schedules, string? Address, List<RequestImage> Images, List<RequestSchedule> ScheduleHistory);
public sealed record RequestHistory(int Status,string? Reason,DateTime Created);
public sealed record RequestSchedule(int Id, DateTime From, DateTime To, string Technician, int Status, DateTime? CustomerConfirmedAt, string? CancelReason = null);
public sealed record RequestImage(string Url, string? Caption);
public sealed record RequestAssignment(int Id, int TechnicianId, string Name, int Status);
public sealed record QuotePage(QuoteResponseDto Quote, int Role, string Shop, int ShopId,
    IReadOnlyList<QuoteLinePresentation> Lines);

// Dữ liệu trình bày Web; không thay đổi DTO hoặc hợp đồng API Mobile.
public sealed record QuoteLinePresentation(int QuoteDetailId, int ItemType, int? CatalogId,
    string Name, int? WarrantyDays, string? WarrantyTerms);

public sealed record BookingPage(string Shop, string Service, CreateRepairRequestDto Request, IReadOnlyList<AddressResponseDto> Addresses, decimal TravelFee=0, decimal PlatformFee=0);
public static class RecordLabels
{
    public static string Request(int s) => s switch {1=>"Chờ tiếp nhận",2=>"Đã tiếp nhận",3=>"Đã từ chối",4=>"Đã phân công",5=>"Đang khảo sát",6=>"Đã báo giá",7=>"Đã duyệt báo giá",8=>"Đang sửa chữa",9=>"Hoàn thành",10=>"Đã thanh toán",11=>"Đã hủy",_=>"Chưa xác định"};
    public static string Quote(int s) => s switch {1=>"Bản nháp",2=>"Chờ phản hồi",3=>"Đã chấp nhận",4=>"Đã từ chối",5=>"Hết hiệu lực",_=>"Chưa xác định"};
}
