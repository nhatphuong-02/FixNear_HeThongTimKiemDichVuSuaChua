using Microsoft.EntityFrameworkCore;
using Microsoft.AspNetCore.RateLimiting;
using FixNear.Infrastructure.Persistence;
using FixNear.Features.Profile.Controllers;
using FixNear.Domain.Models.Shops;
using System.Data;
using FixNear.Infrastructure.Security;

using FixNear.Features.Shops.DTOs;
using FixNear.Features.Shops.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using System.Security.Claims;

namespace FixNear.Features.Shops.Controllers;

[Route("api/shops")]
[ApiController]
[Authorize]
public class ShopController : ControllerBase
{
    private readonly IShopService _shopService;
    private readonly FixNearDbContext _db;

    public ShopController(IShopService shopService, FixNearDbContext db)
    {
        _shopService = shopService;
        _db = db;
    }

    // Lấy UserId từ JWT
    private int GetCurrentUserId()
    {
        var userId = User.FindFirstValue(ClaimTypes.NameIdentifier);

        if (!int.TryParse(userId, out var id))
            throw new UnauthorizedAccessException("Không xác định được tài khoản đăng nhập.");

        return id;
    }

    // Xử lý exception dùng chung
    private async Task<IActionResult> ExecuteAsync(Func<Task<IActionResult>> action)
    {
        try
        {
            return await action();
        }
        catch (UnauthorizedAccessException)
        {
            return Forbid();
        }
        catch (KeyNotFoundException e)
        {
            return NotFound(new { message = e.Message });
        }
        catch (ArgumentException e)
        {
            return BadRequest(new { message = e.Message });
        }
        catch (InvalidOperationException e)
        {
            return BadRequest(new { message = e.Message });
        }
    }

    // Shop List
    [HttpGet("me")]
    public async Task<IActionResult> GetMyShops()
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetMyShopsAsync(GetCurrentUserId());

            return Ok(new
            {
                message = "Lấy danh sách Shop thành công.",
                data = result
            });
        });
    }

    // Shop profile
    [HttpGet("{shopId:int}/profile")]
    public async Task<IActionResult> GetProfile(int shopId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetShopProfileAsync(GetCurrentUserId(), shopId);

            return Ok(new
            {
                message = "Lấy hồ sơ cửa hàng thành công.",
                data = result
            });
        });
    }

    [HttpPut("{shopId:int}/profile")]
    public async Task<IActionResult> UpdateProfile(
        int shopId,
        [FromBody] UpdateShopProfileRequestDto request)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.UpdateShopProfileAsync(GetCurrentUserId(), shopId, request);

            return Ok(new
            {
                message = "Cập nhật hồ sơ cửa hàng thành công."
            });
        });
    }

    // Shop member
    [HttpGet("{shopId:int}/members")]
    public async Task<IActionResult> GetMembers(int shopId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetShopMembersAsync(GetCurrentUserId(), shopId);

            return Ok(new
            {
                message = "Lấy danh sách thành viên Shop thành công.",
                data = result
            });
        });
    }

    [HttpGet("{shopId:int}/members/{shopMemberId:int}")]
    public async Task<IActionResult> GetMemberDetail(int shopId, int shopMemberId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetShopMemberDetailAsync(GetCurrentUserId(), shopId, shopMemberId);

            return Ok(new
            {
                message = "Lấy thông tin thành viên thành công.",
                data = result
            });
        });
    }

    [HttpPut("{shopId:int}/members/{shopMemberId:int}")]
    public async Task<IActionResult> UpdateMember(int shopId, int shopMemberId, [FromBody] UpdateShopMemberRequestDto request)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.UpdateShopMemberAsync(GetCurrentUserId(), shopId, shopMemberId, request);

            return Ok(new
            {
                message = "Cập nhật vai trò thành viên thành công."
            });
        });
    }

    [HttpDelete("{shopId:int}/members/{shopMemberId:int}")]
    public async Task<IActionResult> RemoveMember(int shopId, int shopMemberId)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.RemoveShopMemberAsync(GetCurrentUserId(), shopId, shopMemberId);

            return Ok(new
            {
                message = "Loại bỏ thành viên khỏi Shop thành công."
            });
        });
    }

    // Shop technician

    [HttpGet("{shopId:int}/technicians")]
    public async Task<IActionResult> GetTechnicians(int shopId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetShopTechniciansAsync(GetCurrentUserId(), shopId);

            return Ok(new
            {
                message = "Lấy danh sách kỹ thuật viên thành công.",
                data = result
            });
        });
    }

    [HttpGet("{shopId:int}/technicians/{technicianShopId:int}")]
    public async Task<IActionResult> GetTechnicianDetail(int shopId, int technicianShopId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetShopTechnicianDetailAsync(GetCurrentUserId(), shopId, technicianShopId);

            return Ok(new
            {
                message = "Lấy thông tin kỹ thuật viên thành công.",
                data = result
            });
        });
    }

    [HttpDelete("{shopId:int}/technicians/{technicianShopId:int}")]
    public async Task<IActionResult> RemoveTechnician(int shopId, int technicianShopId)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.RemoveTechnicianAsync(
                GetCurrentUserId(),
                shopId,
                technicianShopId);

            return Ok(new
            {
                message = "Loại bỏ kỹ thuật viên khỏi Shop thành công."
            });
        });
    }

    // Technician Invitation  
    [HttpPost("{shopId:int}/technician-invitations")]
    public async Task<IActionResult> InviteTechnician(int shopId, [FromBody] InviteTechnicianRequestDto request)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.InviteTechnicianAsync(GetCurrentUserId(), shopId, request);

            return Ok(new
            {
                message = "Gửi lời mời hợp tác đến kỹ thuật viên thành công."
            });
        });
    }

    [HttpGet("{shopId:int}/technician-invitations")]
    public async Task<IActionResult> GetTechnicianInvitations(int shopId)
    {
        return await ExecuteAsync(async () =>
        {
            var result = await _shopService.GetTechnicianInvitationsAsync(GetCurrentUserId(), shopId);

            return Ok(new
            {
                message = "Lấy danh sách lời mời Technician thành công.",
                data = result
            });
        });
    }

    // DELETE: api/shops/{shopId}/technician-invitations/{invitationId}
    [HttpDelete("{shopId:int}/technician-invitations/{invitationId:int}")]
    public async Task<IActionResult> CancelTechnicianInvitation(int shopId, int invitationId)
    {
        return await ExecuteAsync(async () =>
        {
            await _shopService.CancelTechnicianInvitationAsync(GetCurrentUserId(), shopId, invitationId);

            return Ok(new
            {
                message = "Hủy lời mời Technician thành công."
            });
        });
    }

    const int MaxBytes=2*1024*1024;
    private static string PathFor(Guid id)=>$"/api/shops/media/{id:D}";
    [HttpGet("{shopId:int}/media"), Authorize(Roles = "2"),AllowAnonymous]
    public async Task<IActionResult> GetMedia(int shopId){var shop=await _db.Shop.AsNoTracking().Where(s=>s.ShopId==shopId).Select(s=>new{s.LogoUrl,s.IsVerified,s.Status}).SingleOrDefaultAsync();if(shop==null||(!(shop.IsVerified&&shop.Status==1)&&(!User.IsInRole("2")||!await Access.Shops(_db,User.UserId()).AnyAsync(m=>m.ShopId==shopId))))return NotFound();return Ok(new{shop.LogoUrl,images=await _db.ShopImage.AsNoTracking().Where(i=>i.ShopId==shopId).OrderBy(i=>i.DisplayOrder).Select(i=>new{i.ShopImageId,i.ImageUrl,i.Caption,i.IsPrimary}).ToListAsync()});}
    [HttpPost("{shopId:int}/logo"), Authorize(Roles = "2"),Consumes("multipart/form-data"),RequestSizeLimit(MaxBytes+65536),RequestFormLimits(MultipartBodyLengthLimit=MaxBytes+65536),EnableRateLimiting("avatar-upload")]
    public Task<IActionResult> UploadLogo(int shopId,IFormFile file,CancellationToken ct)=>Upload(shopId,file,null,true,ct);
    [HttpPost("{shopId:int}/images"), Authorize(Roles = "2"),Consumes("multipart/form-data"),RequestSizeLimit(MaxBytes+65536),RequestFormLimits(MultipartBodyLengthLimit=MaxBytes+65536),EnableRateLimiting("avatar-upload")]
    public Task<IActionResult> UploadImage(int shopId,IFormFile file,[FromForm]string? caption,CancellationToken ct)=>Upload(shopId,file,caption,false,ct);
    private async Task<IActionResult> Upload(int shopId,IFormFile file,string? caption,bool logo,CancellationToken ct)
    {
        if(file==null||file.Length<=0||file.Length>MaxBytes||caption?.Length>200)return BadRequest();using var stream=new MemoryStream((int)file.Length);await file.CopyToAsync(stream,ct);var bytes=stream.ToArray();var type=ProfileApiController.ImageType(bytes);if(type==null||bytes.Length>MaxBytes)return BadRequest(new{message="Chỉ nhận PNG/JPEG hợp lệ, tối đa 2MB."});
        await using var tx=await _db.Database.BeginTransactionAsync(IsolationLevel.Serializable,ct);if(!await Access.CanOperate(_db,User.UserId(),shopId))return NotFound();var shop=await _db.Shop.SingleAsync(s=>s.ShopId==shopId,ct);if(await _db.PartnerRequests.AnyAsync(r=>r.ShopId==shopId&&r.IsOpen,ct))return Conflict(new{message="Shop đang có yêu cầu nghiệp vụ."});var token=Guid.NewGuid();var url=PathFor(token);int? imageId=null;
        if(logo){await _db.ShopMediaFiles.Where(m=>m.ShopId==shopId&&m.IsLogo).ExecuteDeleteAsync(ct);shop.LogoUrl=url;shop.UpdatedAt=DateTime.UtcNow;}
        else {if(await _db.ShopImage.CountAsync(i=>i.ShopId==shopId,ct)>=20)return Conflict(new{message="Tối đa 20 ảnh."});var image=new ShopImage{ShopId=shopId,ImageUrl=url,Caption=caption?.Trim(),CreatedAt=DateTime.UtcNow};_db.ShopImage.Add(image);await _db.SaveChangesAsync(ct);imageId=image.ShopImageId;}
        _db.ShopMediaFiles.Add(new ShopMedia{ShopId=shopId,ShopImageId=imageId,Token=token,IsLogo=logo,ContentType=type,Content=bytes,CreatedAt=DateTime.UtcNow});await _db.SaveChangesAsync(ct);await tx.CommitAsync(ct);return Ok(new{imageId,url,contentType=type,size=bytes.Length});
    }
    [HttpDelete("{shopId:int}/logo"), Authorize(Roles = "2")]
    public Task<IActionResult> DeleteLogo(int shopId)=>Delete(shopId,null);
    [HttpDelete("{shopId:int}/images/{imageId:int}"), Authorize(Roles = "2")]
    public Task<IActionResult> DeleteImage(int shopId,int imageId)=>Delete(shopId,imageId);
    private async Task<IActionResult> Delete(int shopId,int? id){await using var tx=await _db.Database.BeginTransactionAsync(IsolationLevel.Serializable);if(!await Access.CanOperate(_db,User.UserId(),shopId))return NotFound();if(await _db.PartnerRequests.AnyAsync(r=>r.ShopId==shopId&&r.IsOpen))return Conflict();if(id==null){var shop=await _db.Shop.SingleAsync(s=>s.ShopId==shopId);shop.LogoUrl=null;shop.UpdatedAt=DateTime.UtcNow;await _db.ShopMediaFiles.Where(m=>m.ShopId==shopId&&m.IsLogo).ExecuteDeleteAsync();}else{var i=await _db.ShopImage.SingleOrDefaultAsync(x=>x.ShopId==shopId&&x.ShopImageId==id);if(i==null)return NotFound();await _db.ShopMediaFiles.Where(m=>m.ShopId==shopId&&m.ShopImageId==id).ExecuteDeleteAsync();_db.ShopImage.Remove(i);}await _db.SaveChangesAsync();await tx.CommitAsync();return NoContent();}
    [HttpGet("media/{token:guid}"), Authorize(Roles = "2"),AllowAnonymous]
    public async Task<IActionResult> ReadMedia(Guid token){var m=await _db.ShopMediaFiles.AsNoTracking().Where(m=>m.Token==token).Select(m=>new{m.ShopId,m.IsLogo,m.ShopImageId,m.ContentType,m.Content}).SingleOrDefaultAsync();if(m==null)return NotFound();var url=PathFor(token);var canPreview=User.IsInRole("2")&&await Access.Shops(_db,User.UserId()).AnyAsync(x=>x.ShopId==m.ShopId);if(!await _db.Shop.AnyAsync(s=>s.ShopId==m.ShopId&&(canPreview||(s.IsVerified&&s.Status==1))&&(m.IsLogo?s.LogoUrl==url:s.ShopImage.Any(i=>i.ShopImageId==m.ShopImageId&&i.ImageUrl==url))))return NotFound();Response.Headers["X-Content-Type-Options"]="nosniff";Response.Headers.CacheControl="no-store";return File(m.Content,m.ContentType);}
}
