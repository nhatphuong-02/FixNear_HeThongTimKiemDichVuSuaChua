using System.ComponentModel.DataAnnotations;
using FixNear.Domain.Models.Identity;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Configuration;

namespace FixNear.Web.Security;

public static class AdminProvisioning
{
    public static async Task RunAsync(IServiceProvider services)
    {
        // Đọc cấu hình từ User Secrets hoặc biến môi trường
        var configuration = services.GetRequiredService<IConfiguration>();

        var email = configuration["FIXNEAR_ADMIN_EMAIL"]
            ?.Trim().ToLowerInvariant();

        var name = configuration["FIXNEAR_ADMIN_NAME"]
            ?.Trim() ?? "Quản trị FixNear";

        var password = configuration["FIXNEAR_ADMIN_PASSWORD"];

        // Kiểm tra thông tin tài khoản
        if (string.IsNullOrEmpty(email) ||
            email.Length > 200 ||
            !new EmailAddressAttribute().IsValid(email) ||
            name.Length is < 1 or > 200 ||
            string.IsNullOrEmpty(password) ||
            password.Length < 12)
        {
            Console.Error.WriteLine(
                "Cần FIXNEAR_ADMIN_EMAIL hợp lệ, " +
                "FIXNEAR_ADMIN_PASSWORD tối thiểu 12 ký tự " +
                "và FIXNEAR_ADMIN_NAME tùy chọn.");

            Environment.ExitCode = 1;
            return;
        }

        using var scope = services.CreateScope();

        var db = scope.ServiceProvider
            .GetRequiredService<FixNearDbContext>();

        // Kiểm tra email đã tồn tại
        if (await db.User.AnyAsync(u =>
            u.Email != null && u.Email.ToLower() == email))
        {
            Console.Error.WriteLine(
                "Email đã tồn tại. Không thay đổi quyền tài khoản hiện có.");

            Environment.ExitCode = 1;
            return;
        }

        // Khởi tạo tài khoản Admin
        var admin = new User
        {
            Email = email,
            FullName = name,
            Status = 1,
            RoleType = 4,
            CreatedAt = DateTime.UtcNow
        };

        // Mã hóa băm mật khẩu
        admin.PasswordHash = new PasswordHasher<User>()
            .HashPassword(admin, password);

        db.User.Add(admin);

        await db.SaveChangesAsync();

        Console.WriteLine("Đã tạo tài khoản Admin.");
    }
}
