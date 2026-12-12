using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.Partners.Services;

public sealed class ClosedShopFilter(FixNearDbContext db) : IAsyncActionFilter
{
    // Ngăn thực hiện các thao tác thay đổi dữ liệu
    // đối với cửa hàng đã đóng vĩnh viễn.
    public async Task OnActionExecutionAsync(
        ActionExecutingContext context,
        ActionExecutionDelegate next)
    {
        var method = context.HttpContext.Request.Method;

        // Kiểm tra các điều kiện:
        // - Request thuộc đường dẫn API.
        // - Không phải phương thức GET hoặc HEAD.
        // - Người dùng thuộc Role 2.
        // - Request có tham số shopId hợp lệ.
        // - Cửa hàng có trạng thái 6 (đã đóng vĩnh viễn).
        if (context.HttpContext.Request.Path.StartsWithSegments("/api") &&
            method != "GET" &&
            method != "HEAD" &&
            context.HttpContext.User.IsInRole("2") &&
            context.ActionArguments.TryGetValue("shopId", out var value) &&
            value is int shopId &&
            await db.Shop.AnyAsync(s =>
                s.ShopId == shopId &&
                s.Status == 6))
        {
            // Trả về HTTP 409 Conflict và không thực thi Action.
            context.Result = new ConflictObjectResult(new
            {
                message = "Cửa hàng đã đóng vĩnh viễn."
            });

            return;
        }

        // Tiếp tục thực thi Action nếu không thuộc trường hợp bị chặn.
        await next();
    }
}