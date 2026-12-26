using System.Buffers.Binary;
using System.Data;
using System.Security.Claims;
using FixNear.Domain.Models.Identity;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.AspNetCore.RateLimiting;

namespace FixNear.Features.Profile.Controllers;

[ApiController]
[Authorize(Roles = "1,2,3,4")]
[Route("api/profile")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public sealed class ProfileApiController(
    FixNearDbContext db) : ControllerBase
{
    // =========================================================
    // CẤU HÌNH VÀ CÁC HÀM HỖ TRỢ
    // =========================================================

    // Giới hạn dung lượng ảnh đại diện tối đa 2 MB.
    private const int MaxBytes = 2 * 1024 * 1024;

    // Lấy ID của người dùng đang đăng nhập từ JWT.
    private int Uid => int.Parse(
        User.FindFirstValue(ClaimTypes.NameIdentifier)!);

    // Tạo đường dẫn truy cập ảnh đại diện dựa trên Token.
    private static string AvatarPath(Guid token)
        => $"/api/profile/avatars/{token:D}";

    // =========================================================
    // LẤY THÔNG TIN HỒ SƠ CÁ NHÂN
    // =========================================================

    // Lấy thông tin hồ sơ của người dùng đang đăng nhập.
    [HttpGet("me")]
    public async Task<IActionResult> Me(CancellationToken ct)
    {
        // Chỉ lấy thông tin tài khoản đang hoạt động.
        var profile = await db.User
            .AsNoTracking()
            .Where(u =>
                u.UserId == Uid &&
                u.Status == 1)
            .Select(u => new
            {
                u.UserId,
                u.FullName,
                u.Email,
                u.Phone,
                u.RoleType,
                u.AvatarUrl,
                u.DateOfBirth,
                u.Gender,

                // Xác định tài khoản có phải đối tác hay không.
                isPartner = u.ManagerProfile != null &&
                            u.ManagerProfile.IsPartner,

                // Xác định kỹ thuật viên đã được xác minh hay chưa.
                isTechnicianVerified = u.TechnicianProfile != null &&
                                       u.TechnicianProfile.IsVerified
            })
            .SingleOrDefaultAsync(ct);

        return profile == null
            ? NotFound()
            : Ok(profile);
    }

    // =========================================================
    // TẢI LÊN VÀ CẬP NHẬT ẢNH ĐẠI DIỆN
    // =========================================================

    // Cùng hợp đồng cập nhật cho mobile ở cả bốn actor; không nhận UserId từ client.
    [HttpPut("me")]
    [Authorize(Roles = "1,2,3")]
    public async Task<IActionResult> Update(
        FixNear.Features.Profile.DTOs.PersonalProfileInput input, CancellationToken ct)
    {
        var name = input.FullName.Trim();
        if (name.Length < 3 || input.DateOfBirth > DateOnly.FromDateTime(DateTime.UtcNow.AddHours(7)))
            return BadRequest(new { message = "Họ tên cần ít nhất 3 ký tự và ngày sinh không được ở tương lai." });
        var user = await db.User.SingleOrDefaultAsync(u => u.UserId == Uid && u.Status == 1, ct);
        if (user == null) return NotFound();
        user.FullName = name;
        user.DateOfBirth = input.DateOfBirth;
        user.Gender = input.Gender.HasValue ? input.Gender == 1 : null;
        user.UpdatedAt = DateTime.UtcNow;
        await db.SaveChangesAsync(ct);
        return await Me(ct);
    }

    // Cho phép người dùng tải lên hoặc thay đổi ảnh đại diện.
    // Sử dụng multipart/form-data để nhận tệp ảnh.
    [HttpPost("avatar")]
    [Consumes("multipart/form-data")]
    [RequestSizeLimit(MaxBytes + 65536)]
    [RequestFormLimits(MultipartBodyLengthLimit = MaxBytes + 65536)]
    [EnableRateLimiting("avatar-upload")]
    public async Task<IActionResult> Upload(
        IFormFile file,
        CancellationToken ct)
    {
        // Kiểm tra tệp có tồn tại và dung lượng có hợp lệ hay không.
        if (file == null ||
            file.Length <= 0 ||
            file.Length > MaxBytes)
        {
            return BadRequest(new
            {
                message = "Ảnh phải có dung lượng từ 1 byte đến 2 MB."
            });
        }

        // Đọc nội dung ảnh vào bộ nhớ dưới dạng mảng byte.
        using var buffer = new MemoryStream((int)file.Length);

        await file.CopyToAsync(buffer, ct);

        var bytes = buffer.ToArray();

        // Kiểm tra định dạng và kích thước ảnh thông qua nội dung tệp.
        var mediaType = ImageType(bytes);

        // Chỉ chấp nhận ảnh PNG hoặc JPEG.
        // Kích thước tối đa của ảnh là 4096×4096 pixel.
        if (bytes.Length > MaxBytes || mediaType == null)
        {
            return BadRequest(new
            {
                message = "Chỉ chấp nhận PNG hoặc JPEG có kích thước tối đa 4096×4096 pixel."
            });
        }

        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable, ct);

        // Kiểm tra tài khoản người dùng vẫn đang hoạt động.
        var user = await db.User
            .SingleOrDefaultAsync(u =>
                u.UserId == Uid &&
                u.Status == 1,
                ct);

        if (user == null)
            return Unauthorized();

        // Kiểm tra người dùng đã có ảnh đại diện trong database hay chưa.
        var avatar = await db.UserAvatars
            .SingleOrDefaultAsync(a =>
                a.UserId == user.UserId,
                ct);

        // Nếu chưa có ảnh đại diện thì tạo bản ghi mới.
        if (avatar == null)
        {
            avatar = new UserAvatar
            {
                UserId = user.UserId
            };

            db.UserAvatars.Add(avatar);
        }

        // Tạo Token mới mỗi khi thay đổi ảnh đại diện.
        // Đường dẫn ảnh cũ sẽ không còn truy cập được.
        avatar.Token = Guid.NewGuid();

        // Lưu trực tiếp nội dung ảnh vào database.
        avatar.ContentType = mediaType;
        avatar.Content = bytes;
        avatar.UpdatedAt = DateTime.UtcNow;

        // Cập nhật đường dẫn ảnh đại diện trong hồ sơ người dùng.
        user.AvatarUrl = AvatarPath(avatar.Token);
        user.UpdatedAt = avatar.UpdatedAt;

        await db.SaveChangesAsync(ct);
        await tx.CommitAsync(ct);

        return Ok(new
        {
            avatarUrl = user.AvatarUrl,
            contentType = mediaType,
            size = bytes.Length
        });
    }

    // =========================================================
    // XÓA ẢNH ĐẠI DIỆN
    // =========================================================

    // Xóa ảnh đại diện của người dùng đang đăng nhập.
    [HttpDelete("avatar")]
    public async Task<IActionResult> Delete(CancellationToken ct)
    {
        await using var tx = await db.Database
            .BeginTransactionAsync(IsolationLevel.Serializable, ct);

        // Kiểm tra tài khoản người dùng đang hoạt động.
        var user = await db.User
            .SingleOrDefaultAsync(u =>
                u.UserId == Uid &&
                u.Status == 1,
                ct);

        if (user == null)
            return Unauthorized();

        // Tìm bản ghi ảnh đại diện hiện tại.
        var avatar = await db.UserAvatars
            .SingleOrDefaultAsync(a =>
                a.UserId == user.UserId,
                ct);

        // Xóa dữ liệu ảnh khỏi database nếu tồn tại.
        if (avatar != null)
            db.UserAvatars.Remove(avatar);

        // Xóa đường dẫn ảnh đại diện trong hồ sơ người dùng.
        user.AvatarUrl = null;
        user.UpdatedAt = DateTime.UtcNow;

        await db.SaveChangesAsync(ct);
        await tx.CommitAsync(ct);

        return Ok(new
        {
            avatarUrl = (string?)null
        });
    }

    // =========================================================
    // TRUY CẬP ẢNH ĐẠI DIỆN
    // =========================================================

    // Ảnh đại diện là ảnh hiển thị công khai,
    // không phải tài liệu xác minh riêng tư.
    //
    // API không yêu cầu đăng nhập để các giao diện khác
    // có thể hiển thị ảnh đại diện của người dùng.
    //
    // Chỉ truy cập ảnh thông qua Token,
    // không nhận tên tệp hoặc đường dẫn trên ổ đĩa.
    [AllowAnonymous]
    [HttpGet("avatars/{token:guid}")]
    public async Task<IActionResult> Read(
        Guid token,
        CancellationToken ct)
    {
        var path = AvatarPath(token);

        // Chỉ trả về ảnh nếu:
        // - Token ảnh hợp lệ.
        // - Tài khoản sở hữu ảnh đang hoạt động.
        // - Đường dẫn ảnh vẫn là ảnh đại diện hiện tại của tài khoản.
        var avatar = await db.UserAvatars
            .AsNoTracking()
            .Where(a =>
                a.Token == token &&
                db.User.Any(u =>
                    u.UserId == a.UserId &&
                    u.Status == 1 &&
                    u.AvatarUrl == path))
            .Select(a => new
            {
                a.ContentType,
                a.Content
            })
            .SingleOrDefaultAsync(ct);

        // Không trả về dữ liệu nếu ảnh không tồn tại
        // hoặc định dạng ảnh không được hỗ trợ.
        if (avatar == null ||
            avatar.ContentType is not ("image/png" or "image/jpeg"))
        {
            return NotFound();
        }

        // Ngăn trình duyệt tự suy đoán kiểu nội dung của tệp.
        Response.Headers["X-Content-Type-Options"] = "nosniff";

        // Trả về dữ liệu ảnh với Content-Type tương ứng.
        return File(avatar.Content, avatar.ContentType);
    }

    // =========================================================
    // KIỂM TRA KÍCH THƯỚC ẢNH
    // =========================================================

    // Chiều rộng và chiều cao phải nằm trong khoảng
    // từ 1 đến 4096 pixel.
    private static bool Dimensions(uint w, uint h)
        => w is >= 1 and <= 4096 &&
           h is >= 1 and <= 4096;

    // =========================================================
    // KIỂM TRA ĐỊNH DẠNG VÀ CẤU TRÚC TỆP ẢNH
    // =========================================================

    // Kiểm tra cấu trúc cơ bản của ảnh thông qua dữ liệu nhị phân.
    //
    // Lưu ý:
    // - Không dựa vào phần mở rộng hoặc Content-Type do client gửi.
    // - Chỉ hỗ trợ định dạng PNG và JPEG.
    // - Không chấp nhận SVG hoặc HTML.
    // - Không thực hiện giải mã toàn bộ ảnh.
    // - Không thay thế cho chức năng quét mã độc.
    internal static string? ImageType(byte[] bytes)
    {
        // Sử dụng Span để truy cập dữ liệu nhị phân của tệp
        // mà không cần tạo thêm mảng byte.
        var b = bytes.AsSpan();

        // =====================================================
        // KIỂM TRA ĐỊNH DẠNG PNG
        // =====================================================

        // Kiểm tra các thành phần cơ bản của PNG:
        // - Độ dài dữ liệu tối thiểu.
        // - Chữ ký nhận diện PNG.
        // - Độ dài và tên của khối IHDR.
        // - Sự tồn tại của khối kết thúc IEND.
        // - Chiều rộng và chiều cao hợp lệ.
        if (b.Length >= 45 &&
            b.StartsWith(new byte[]
            {
                137, 80, 78, 71, 13, 10, 26, 10
            }) &&
            BinaryPrimitives.ReadUInt32BigEndian(b[8..12]) == 13 &&
            b[12..16].SequenceEqual("IHDR"u8) &&
            b[^12..^8].SequenceEqual(new byte[] { 0, 0, 0, 0 }) &&
            b[^8..^4].SequenceEqual("IEND"u8) &&
            Dimensions(
                BinaryPrimitives.ReadUInt32BigEndian(b[16..20]),
                BinaryPrimitives.ReadUInt32BigEndian(b[20..24])))
        {
            return "image/png";
        }

        // =====================================================
        // KIỂM TRA ĐỊNH DẠNG JPEG
        // =====================================================

        // Kiểm tra độ dài tối thiểu và các Marker của JPEG:
        // - SOI (Start of Image): FF D8.
        // - EOI (End of Image): FF D9.
        if (b.Length < 12 ||
            b[0] != 255 ||
            b[1] != 216 ||
            b[^2] != 255 ||
            b[^1] != 217)
        {
            return null;
        }

        // Bắt đầu đọc các Segment sau Marker SOI.
        var p = 2;

        while (p < b.Length - 3)
        {
            // Marker của JPEG phải bắt đầu bằng byte FF.
            if (b[p++] != 255)
                return null;

            // Bỏ qua các byte FF lặp lại trước Marker.
            while (p < b.Length && b[p] == 255)
                p++;

            // Kiểm tra tránh truy cập vượt giới hạn dữ liệu.
            if (p >= b.Length)
                return null;

            var marker = b[p++];

            // Dừng nếu gặp SOS hoặc EOI trước khi tìm được
            // thông tin kích thước ảnh.
            if (marker is 0xDA or 0xD9)
                return null;

            // Kiểm tra còn đủ dữ liệu để đọc độ dài Segment.
            if (p + 2 > b.Length)
                return null;

            int length = BinaryPrimitives
                .ReadUInt16BigEndian(b.Slice(p, 2));

            // Kiểm tra độ dài Segment hợp lệ
            // và không vượt quá kích thước dữ liệu tệp.
            if (length < 2 || p + length > b.Length)
                return null;

            // Các Marker SOF được hỗ trợ:
            // 0xC0: Baseline DCT.
            // 0xC1: Extended Sequential DCT.
            // 0xC2: Progressive DCT.
            //
            // Các Segment này chứa thông tin chiều rộng
            // và chiều cao của ảnh JPEG.
            if (marker is 0xC0 or 0xC1 or 0xC2)
            {
                if (length < 8)
                    return null;

                // Đọc chiều rộng và chiều cao từ Segment SOF.
                // Chỉ chấp nhận ảnh có kích thước hợp lệ.
                return Dimensions(
                    BinaryPrimitives.ReadUInt16BigEndian(
                        b.Slice(p + 5, 2)),
                    BinaryPrimitives.ReadUInt16BigEndian(
                        b.Slice(p + 3, 2)))
                    ? "image/jpeg"
                    : null;
            }

            // Di chuyển đến Segment tiếp theo.
            p += length;
        }

        // Không tìm thấy cấu trúc ảnh hợp lệ.
        return null;
    }
}
