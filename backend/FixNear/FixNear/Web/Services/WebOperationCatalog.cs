using System.ComponentModel.DataAnnotations;
using System.Reflection;
using System.Security.Claims;
using System.Text.RegularExpressions;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc.Controllers;
using Microsoft.AspNetCore.Mvc.Infrastructure;
using Microsoft.AspNetCore.Mvc.Routing;
using Microsoft.AspNetCore.Mvc.ModelBinding;

namespace FixNear.Web.Services;

public sealed record FieldChoice(string Label, long Value);
public sealed record WebField(string Name, string Kind, bool Required, string? DefaultValue = null,
    IReadOnlyList<WebField>? Fields = null, WebField? Item = null, IReadOnlyList<FieldChoice>? Choices = null,
    int? MinLength = null, int? MaxLength = null, string? Min = null, string? Max = null);
public sealed record WebParameter(string Source, WebField Field);
public sealed record WebOperation(string Id, string Group, string Title, string Method, string Path, IReadOnlyList<WebParameter> Parameters, bool Public);

public sealed class WebOperationCatalog(IActionDescriptorCollectionProvider actions)
{

    private static readonly Regex RouteParameter = new(@"\{([^}:?]+)(?:[^}]*)\}", RegexOptions.Compiled);
    private static readonly Dictionary<string,string> Groups = new()
    {
        ["AccountSecurity"]="Bảo mật tài khoản", ["Billing"]="Đối soát và nghiệm thu", ["Customers"]="Hồ sơ và yêu cầu sửa chữa",
        ["Invoices"]="Hóa đơn", ["Manager"]="Quản lý vận hành", ["Messaging"]="Tin nhắn", ["Notifications"]="Thông báo",
        ["Payments"]="Thanh toán", ["Quotes"]="Báo giá", ["Repairs"]="Lịch và danh mục hạng mục", ["Reviews"]="Đánh giá",
        ["Shops"]="Cửa hàng và vật tư", ["Technicians"]="Công việc kỹ thuật viên", ["Locations"]="Địa chỉ", ["ServiceCatalog"]="Dịch vụ"
    };
    private static readonly Dictionary<string,string> Titles = new()
    {
        ["AccountSecurity.RequestChangePasswordOtp"]="Gửi OTP đổi mật khẩu", ["AccountSecurity.ChangePassword"]="Đổi mật khẩu", ["AccountSecurity.RequestChangeEmailOtp"]="Gửi OTP đổi email", ["AccountSecurity.ChangeEmail"]="Đổi email", ["AccountSecurity.RequestChangePhoneOtp"]="Gửi OTP đổi số điện thoại", ["AccountSecurity.ChangePhone"]="Đổi số điện thoại",
        ["BillingWorkflow.UpdateBank"]="Cập nhật tài khoản ngân hàng", ["BillingWorkflow.AcceptCompletion"]="Nghiệm thu sửa chữa", ["BillingWorkflow.GetTransferInfo"]="Thông tin chuyển khoản", ["PaymentConfirmation.Confirm"]="Xác nhận chuyển khoản",
        ["Customer.GetCustomerProfileAsync"]="Hồ sơ của tôi", ["Customer.UpdateProfileAsync"]="Cập nhật hồ sơ", ["Customer.GetAddressesAsync"]="Địa chỉ của tôi", ["Customer.AddAddressAsync"]="Thêm địa chỉ", ["Customer.ReplaceAddressAsync"]="Thay địa chỉ", ["Customer.SetDefaultAddressAsync"]="Đặt địa chỉ mặc định", ["Customer.CreateRepairRequestAsync"]="Gửi yêu cầu sửa chữa",
        ["CustomerQuoteList.List"]="Báo giá của yêu cầu", ["CustomerRepairQuery.GetMyRepairRequests"]="Yêu cầu của tôi", ["CustomerRepairQuery.GetMyRepairRequest"]="Chi tiết yêu cầu", ["CustomerRepairQuery.RespondSchedule"]="Phản hồi lịch hẹn", ["CustomerInvoiceLookup.GetInvoiceForRepair"]="Hóa đơn của yêu cầu",
        ["Invoice.CreateInvoice"]="Phát hành hóa đơn", ["Invoice.GetInvoice"]="Chi tiết hóa đơn", ["ManagerBillingLookup.Get"]="Theo dõi thanh toán yêu cầu",
        ["Locations.GetProvinces"]="Danh sách tỉnh/thành", ["Locations.GetWards"]="Danh sách phường/xã",
        ["Manager.GetImages"]="Ảnh cửa hàng", ["Manager.AddImage"]="Thêm ảnh cửa hàng", ["Manager.UpdateImage"]="Sửa ảnh cửa hàng", ["Manager.DeleteImage"]="Xóa ảnh cửa hàng", ["Manager.SetPrimaryImage"]="Chọn ảnh chính", ["Manager.GetSystemServices"]="Danh mục dịch vụ hệ thống", ["Manager.GetShopServices"]="Dịch vụ cửa hàng", ["Manager.GetShopServiceDetail"]="Chi tiết dịch vụ cửa hàng", ["Manager.AddShopService"]="Thêm dịch vụ cửa hàng", ["Manager.UpdateShopService"]="Sửa dịch vụ cửa hàng", ["Manager.DeactivateShopService"]="Ngừng dịch vụ", ["Manager.ActivateShopService"]="Kích hoạt dịch vụ", ["Manager.GetServicePrices"]="Bảng giá dịch vụ", ["Manager.GetServicePrice"]="Chi tiết giá dịch vụ", ["Manager.AddServicePrice"]="Thêm giá dịch vụ", ["Manager.UpdateServicePrice"]="Sửa giá dịch vụ", ["Manager.GetRepairRequests"]="Yêu cầu sửa chữa cửa hàng", ["Manager.GetRepairRequestDetail"]="Chi tiết yêu cầu cửa hàng", ["Manager.AcceptRepairRequest"]="Tiếp nhận yêu cầu", ["Manager.RejectRepairRequest"]="Từ chối yêu cầu", ["Manager.AssignRepairTechnician"]="Phân công kỹ thuật viên", ["Manager.ReassignRepairTechnician"]="Phân công lại kỹ thuật viên", ["Manager.GetManagerRepairSchedules"]="Lịch sửa chữa cửa hàng", ["Manager.CreateManagerRepairSchedule"]="Đề xuất lịch sửa chữa (chờ khách xác nhận)", ["Manager.CancelRepairSchedule"]="Hủy lịch sửa chữa",
        ["MessageAttachment.Upload"]="Gửi ảnh", ["MessageAttachment.Download"]="Xem / tải ảnh", ["Messaging.Create"]="Mở hội thoại", ["Messaging.GetConversations"]="Danh sách hội thoại", ["Messaging.GetConversation"]="Chi tiết hội thoại", ["Messaging.GetMessages"]="Đọc tin nhắn", ["Messaging.GetUnreadCount"]="Tin nhắn chưa đọc", ["Messaging.MarkRead"]="Đánh dấu hội thoại đã đọc", ["Messaging.SendMessage"]="Gửi tin nhắn",
        ["Notification.GetNotifications"]="Danh sách thông báo", ["Notification.GetUnreadCount"]="Số thông báo chưa đọc", ["Notification.MarkAsRead"]="Đánh dấu thông báo đã đọc", ["Notification.MarkAllAsRead"]="Đọc tất cả thông báo",
        ["Payment.CreatePayment"]="Tạo thanh toán", ["Payment.GetPayment"]="Chi tiết thanh toán", ["ManagerQuoteList.List"]="Báo giá của cửa hàng", ["Quote.CreateQuote"]="Lập báo giá", ["Quote.UpdateDraft"]="Chỉnh sửa báo giá nháp", ["Quote.GetQuote"]="Chi tiết báo giá", ["Quote.SendQuote"]="Gửi báo giá", ["Quote.AcceptQuote"]="Chấp nhận báo giá", ["Quote.RejectQuote"]="Từ chối báo giá",
        ["RepairItem.CreateRepairItem"]="Tạo hạng mục sửa chữa", ["UpcomingSchedules.GetCustomerSchedules"]="Lịch hẹn khách hàng", ["UpcomingSchedules.GetTechnicianSchedules"]="Lịch hẹn kỹ thuật viên", ["UpcomingSchedules.GetShopSchedules"]="Lịch hẹn cửa hàng", ["UpcomingSchedules.GetCustomerCalendar"]="Lịch sửa chữa khách hàng", ["UpcomingSchedules.GetTechnicianCalendar"]="Lịch sửa chữa kỹ thuật viên",
        ["Review.CreateReview"]="Viết đánh giá", ["Review.GetShopReviews"]="Đánh giá cửa hàng", ["Review.GetTechnicianReviews"]="Đánh giá kỹ thuật viên", ["Review.ReplyToReview"]="Phản hồi đánh giá",
        ["ServiceCategory.GetCategoriesAsync"]="Danh mục dịch vụ", ["ServiceCategory.GetCategoryByIdAsync"]="Chi tiết danh mục", ["Service.GetServicesAsync"]="Tất cả dịch vụ", ["Service.SearchServices"]="Tìm kiếm dịch vụ", ["Service.SuggestServices"]="Gợi ý dịch vụ từ triệu chứng", ["Service.GetServiceByIdAsync"]="Chi tiết dịch vụ",
        ["Shop.GetMyShops"]="Cửa hàng của tôi", ["Shop.GetProfile"]="Hồ sơ cửa hàng", ["Shop.UpdateProfile"]="Cập nhật cửa hàng", ["Shop.GetMembers"]="Thành viên cửa hàng", ["Shop.GetMemberDetail"]="Chi tiết thành viên", ["Shop.UpdateMember"]="Cập nhật thành viên", ["Shop.RemoveMember"]="Xóa thành viên", ["Shop.GetTechnicians"]="Kỹ thuật viên cửa hàng", ["Shop.GetTechnicianDetail"]="Chi tiết kỹ thuật viên", ["Shop.RemoveTechnician"]="Gỡ kỹ thuật viên", ["Shop.InviteTechnician"]="Mời kỹ thuật viên", ["Shop.GetTechnicianInvitations"]="Danh sách lời mời", ["Shop.CancelTechnicianInvitation"]="Hủy lời mời",
        ["ShopDiscovery.GetNearbyShops"]="Cửa hàng gần đây", ["ShopDiscovery.GetNearbyShopsByService"]="Cửa hàng theo dịch vụ", ["ShopPublic.GetPublicProfile"]="Thông tin công khai cửa hàng", ["ShopPublic.GetPublicServices"]="Dịch vụ và giá công khai",
        ["ShopRepairItem.GetCatalog"]="Danh mục hạng mục hệ thống", ["ShopRepairItem.GetShopItems"]="Hạng mục cửa hàng", ["ShopRepairItem.AddItem"]="Thêm hạng mục cửa hàng", ["ShopRepairItem.UpdateItem"]="Sửa hạng mục cửa hàng", ["ShopRepairPart.GetCatalog"]="Danh mục linh kiện hệ thống", ["ShopRepairPart.GetShopParts"]="Linh kiện cửa hàng", ["ShopRepairPart.Add"]="Thêm linh kiện", ["ShopRepairPart.Update"]="Sửa linh kiện", ["ShopRepairSearch.Search"]="Tìm yêu cầu sửa chữa cửa hàng",
        ["TechnicianAssignment.GetMyAssignments"]="Công việc của tôi", ["TechnicianAssignment.GetAssignment"]="Chi tiết công việc", ["TechnicianAssignment.AcceptAssignment"]="Nhận công việc", ["TechnicianAssignment.RejectAssignment"]="Từ chối công việc", ["TechnicianAssignmentSearch.Search"]="Tìm kiếm công việc", ["TechnicianBillingRead.Get"]="Thông tin thanh toán công việc", ["Technician.GetProfile"]="Hồ sơ kỹ thuật viên", ["Technician.UpdateProfile"]="Cập nhật hồ sơ kỹ thuật viên", ["Technician.GetMyShops"]="Cửa hàng đang tham gia", ["Technician.GetSchedules"]="Lịch làm việc", ["TechnicianInvitation.GetMyInvitations"]="Lời mời tham gia", ["TechnicianInvitation.Accept"]="Chấp nhận lời mời", ["TechnicianInvitation.Reject"]="Từ chối lời mời", ["TechnicianRepair.StartSurvey"]="Bắt đầu khảo sát", ["TechnicianRepair.CompleteSurvey"]="Hoàn thành khảo sát", ["TechnicianRepair.StartRepair"]="Bắt đầu sửa chữa", ["TechnicianRepair.RecordPartUsage"]="Ghi nhận linh kiện sử dụng", ["TechnicianRepair.CompleteRepair"]="Hoàn thành sửa chữa", ["TechnicianSurveyRead.Get"]="Kết quả khảo sát"
    };

    public IReadOnlyList<WebOperation> ForUser(ClaimsPrincipal user)
    {
        var role = user.FindFirstValue(ClaimTypes.Role) ?? "";
        var result = new List<WebOperation>();
        foreach (var action in actions.ActionDescriptors.Items.OfType<ControllerActionDescriptor>())
        {
            var ns = action.ControllerTypeInfo.Namespace ?? "";
            if (!ns.StartsWith("FixNear.Features.", StringComparison.Ordinal) || action.ControllerName == "Auth" || ns.StartsWith("FixNear.Features.Partners.", StringComparison.Ordinal) || ns.StartsWith("FixNear.Features.Admin.", StringComparison.Ordinal) || ns.StartsWith("FixNear.Features.Profile.", StringComparison.Ordinal) || ns.StartsWith("FixNear.Features.Expansion.", StringComparison.Ordinal)) continue;
            if (action.ControllerName == "Quote" && action.MethodInfo.Name is ("GetVersions" or "UpdateDraft")) continue;
            if (action.ControllerName is "Complaints" or "Fees" or "Warranties" or "WorkShifts" or "Revenue" or "AdminCatalog" or "CatalogProposals") continue;
            if (action.ControllerName == "Notification" && action.MethodInfo.Name is ("RegisterDevice" or "ListDevices" or "UnregisterDevice")) continue;
            // Tải ảnh đánh giá qua trang Ledger; không sinh form API thô.
            if (action.ControllerName == "Review" && action.MethodInfo.Name is ("CreateReviewUpload" or "GetReviewImage")) continue;
            var path = action.AttributeRouteInfo?.Template?.TrimStart('/');
            if (path is null || !path.StartsWith("api/", StringComparison.OrdinalIgnoreCase)) continue;
            // These operations were intentionally excluded from the original dynamic web menu.
            if (action.ControllerName is "CatalogProposals" or "Complaints" or "Revenue" or "WorkShifts" or "AdminCatalog" ||
                (action.ControllerName == "Notification" && (action.MethodInfo.Name is "RegisterDevice" or "ListDevices" or "UnregisterDevice")) ||
                (action.ControllerName == "Shop" && (action.MethodInfo.Name is "GetMedia" or "UploadLogo" or "UploadImage" or "DeleteLogo" or "DeleteImage" or "ReadMedia"))) continue;
            var id = (action.ControllerName, action.MethodInfo.Name) switch
            {
                ("Quote", "GetVersions") => "QuoteVersions.List",
                ("Quote", "GetManagerQuotes") => "ManagerQuoteList.List",
                ("Quote", "GetCustomerQuotes") => "CustomerQuoteList.List",
                ("Payment", "Confirm") => "PaymentConfirmation.Confirm",
                ("Payment", "ConfirmCash") => "PaymentConfirmation.ConfirmCash",
                ("Warranties", "ListPolicies") => "WarrantyPolicies.List",
                ("Warranties", "Set") => "WarrantyPolicies.Set",
                ("Warranties", "ListWarranties") => "Warranties.List",
                ("Warranties", "WarrantyDetail") => "Warranties.Detail",
                ("Warranties", "CreateRequest") => "Warranties.Create",
                ("Warranties", "ListRequests") => "WarrantyRequests.List",
                ("Warranties", "RequestDetail") => "WarrantyRequests.Detail",
                ("Warranties", "Assign" or "Start" or "Complete" or "Resolve" or "Reject" or "Cancel" or "Inspect" or "ProposeSchedule" or "RespondSchedule" or "CancelSchedule" or "Feedback" or "ListSchedules") => "WarrantyRequests." + action.MethodInfo.Name,
                _ => action.ControllerName + "." + action.MethodInfo.Name
            };
            var allowAnonymous = action.MethodInfo.IsDefined(typeof(AllowAnonymousAttribute), true) || action.ControllerTypeInfo.IsDefined(typeof(AllowAnonymousAttribute), true);
            var auth = action.ControllerTypeInfo.GetCustomAttributes<AuthorizeAttribute>(true).Concat(action.MethodInfo.GetCustomAttributes<AuthorizeAttribute>(true)).ToArray();
            var isPublic = allowAnonymous || auth.Length == 0;
            if (!isPublic && (string.IsNullOrEmpty(role) || auth.Any(a => !string.IsNullOrWhiteSpace(a.Roles) && !a.Roles.Split(',').Select(s=>s.Trim()).Contains(role)))) continue;
            // Shop management API checks membership internally; show its operations to Manager only.
            if (action.ControllerName == "Shop" && role != "2") continue;
            if (action.ControllerName == "Quote" && role == "4" && action.MethodInfo.Name != "GetVersions") continue;
            var feature = ns.Split('.')[2];
            if (id.StartsWith("PaymentConfirmation.", StringComparison.Ordinal)) feature = "Billing";
            if (feature is "Warranties" or "Fees") feature = "V8";
            var group = Groups.GetValueOrDefault(feature, "Nghiệp vụ");
            var parameters = new List<WebParameter>();
            var routeNames = RouteParameter.Matches(path).Select(m => m.Groups[1].Value).ToHashSet(StringComparer.OrdinalIgnoreCase);
            foreach (var p in action.Parameters.OfType<ControllerParameterDescriptor>())
            {
                var type = p.ParameterType;
                if (type == typeof(CancellationToken) || p.BindingInfo?.BindingSource == BindingSource.Services) continue;
                var source = typeof(IFormFile).IsAssignableFrom(type) ? "file" : routeNames.Contains(p.Name) ? "route" : (p.BindingInfo?.BindingSource == BindingSource.Body || p.ParameterInfo.IsDefined(typeof(Microsoft.AspNetCore.Mvc.FromBodyAttribute), true)) ? "body" : "query";
                var pi = p.ParameterInfo;
                var required = source == "route" || (!pi.HasDefaultValue && new NullabilityInfoContext().Create(pi).ReadState == NullabilityState.NotNull);
                var defaultValue = pi.HasDefaultValue && pi.DefaultValue is not null ? Convert.ToString(pi.DefaultValue, System.Globalization.CultureInfo.InvariantCulture) : null;
                parameters.Add(new(source, Describe(p.Name, type, required, pi.GetCustomAttributes().OfType<Attribute>().ToArray(), defaultValue, 0)));
            }
            foreach (var method in action.MethodInfo.GetCustomAttributes().OfType<IActionHttpMethodProvider>().SelectMany(x => x.HttpMethods).Distinct())
                result.Add(new(id, group, Titles.GetValueOrDefault(id, FriendlyTitle(action.MethodInfo.Name, group)), method, RouteParameter.Replace(path,"{$1}"), parameters, isPublic));
        }
        return result.OrderBy(o=>o.Group).ThenBy(o=>o.Method=="GET"?0:1).ThenBy(o=>o.Title).ToArray();
    }

    // Không hiển thị tên phương thức C# khi chức năng mới chưa có tiêu đề riêng.
    private static string FriendlyTitle(string method, string group)
    {
        var verb = method switch
        {
            "ConfirmCash" => "Xác nhận thanh toán tiền mặt",
            "RespondSchedule" => "Phản hồi lịch hẹn",
            "GetVersions" => "Lịch sử phiên bản báo giá",
            "List" => "Danh sách",
            "Get" or "Detail" => "Chi tiết",
            "Create" or "Add" => "Thêm mới",
            "Update" => "Cập nhật",
            "Cancel" => "Hủy yêu cầu",
            _ => "Tra cứu và xử lý"
        };
        return verb + " – " + group;
    }

    private static string? PropertyDefault(PropertyInfo p, object? instance)
    {
        if (instance is null || !p.CanRead) return null;
        var v = p.GetValue(instance);
        if (v is bool b) return b ? "true" : "false";
        if (v is Enum) return Convert.ToInt64(v).ToString(System.Globalization.CultureInfo.InvariantCulture);
        if (v is int i && i != 0) return i.ToString(System.Globalization.CultureInfo.InvariantCulture);
        if (v is decimal d && d != 0) return d.ToString(System.Globalization.CultureInfo.InvariantCulture);
        return null;
    }

    private static WebField Describe(string name, Type type, bool required, Attribute[] attrs, string? defaultValue, int depth)
    {
        type = Nullable.GetUnderlyingType(type) ?? type;
        required |= attrs.OfType<RequiredAttribute>().Any();
        var length = attrs.OfType<StringLengthAttribute>().FirstOrDefault();
        var range = attrs.OfType<RangeAttribute>().FirstOrDefault();
        var minLength = length?.MinimumLength ?? attrs.OfType<MinLengthAttribute>().FirstOrDefault()?.Length;
        var maxLength = length?.MaximumLength ?? attrs.OfType<MaxLengthAttribute>().FirstOrDefault()?.Length;
        string kind;
        if (typeof(IFormFile).IsAssignableFrom(type)) kind="file";
        else if (type == typeof(string)) kind = name.Contains("password",StringComparison.OrdinalIgnoreCase) ? "password" : attrs.OfType<EmailAddressAttribute>().Any() || name.Contains("email",StringComparison.OrdinalIgnoreCase) ? "email" : "string";
        else if (type == typeof(bool)) kind="boolean";
        else if (type.IsEnum) return new(name,"enum",required,defaultValue,Choices:Enum.GetValues(type).Cast<object>().Select(v=>new FieldChoice(v.ToString()!,Convert.ToInt64(v))).ToArray());
        else if (type == typeof(DateOnly)) kind="date";
        else if (type == typeof(TimeOnly) || type == typeof(TimeSpan)) kind="time";
        else if (type == typeof(DateTime) || type == typeof(DateTimeOffset)) kind="datetime-local";
        else if (type.IsPrimitive || type == typeof(decimal)) kind=type==typeof(float)||type==typeof(double)||type==typeof(decimal)?"decimal":"number";
        else if (type.IsArray || type.IsGenericType && typeof(System.Collections.IEnumerable).IsAssignableFrom(type))
        { var item = type.IsArray ? type.GetElementType()! : type.GetGenericArguments()[0]; return new(name,"array",required,Item:Describe("item",item,true,[],null,depth+1),MinLength:minLength,MaxLength:maxLength); }
        else if (depth < 6 && type.Namespace?.StartsWith("FixNear") == true)
        {
            var instance = type.GetConstructor(Type.EmptyTypes) is not null ? Activator.CreateInstance(type) : null;
            return new(name,"object",required,Fields:type.GetProperties(BindingFlags.Public|BindingFlags.Instance).Where(p=>p.CanWrite && p.GetIndexParameters().Length==0 && !p.IsDefined(typeof(System.Text.Json.Serialization.JsonIgnoreAttribute))).Select(p=>Describe(System.Text.Json.JsonNamingPolicy.CamelCase.ConvertName(p.Name),p.PropertyType,new NullabilityInfoContext().Create(p).ReadState==NullabilityState.NotNull,p.GetCustomAttributes().OfType<Attribute>().ToArray(),PropertyDefault(p,instance),depth+1)).ToArray());
        }
        else kind="string";
        return new(name,kind,required,defaultValue,MinLength:minLength,MaxLength:maxLength,Min:range?.Minimum.ToString(),Max:range?.Maximum.ToString());
    }
}
