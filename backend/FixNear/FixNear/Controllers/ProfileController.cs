using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using FixNear.Web.Security;
using FixNear.Web.ViewModels;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Controllers;
[Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3,4")]
[ResponseCache(NoStore = true, Location = ResponseCacheLocation.None)]
public class ProfileController(FixNearDbContext db) : Controller
{
    private async Task<ProfileViewModel?> LoadAsync()
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var id)) return null;
        var model = await db.User.AsNoTracking().Where(u => u.UserId == id).Select(u => new ProfileViewModel
        {
            FullName = u.FullName, RoleType = u.RoleType, IsPartner=u.ManagerProfile!=null&&u.ManagerProfile.IsPartner, Email = u.Email, Phone = u.Phone,
            AvatarUrl = u.AvatarUrl, DateOfBirth = u.DateOfBirth, Gender = u.Gender
        }).SingleOrDefaultAsync();
        if (model?.RoleType == 3)
        {
            var tech = await db.TechnicianProfile.AsNoTracking().Where(t => t.UserId == id).Select(t => new { t.ExperienceYears, t.Introduction, t.RatingAverage, ServiceIds = t.TechnicianSpecialization.Select(s => s.ServiceId).ToList() }).SingleOrDefaultAsync();
            if (tech is not null) { model.ExperienceYears = tech.ExperienceYears; model.Introduction = tech.Introduction; model.RatingAverage = tech.RatingAverage; model.ServiceIds = tech.ServiceIds; }
            model.OpenSpecializationRequestId = await db.PartnerRequests.AsNoTracking()
                .Where(r => r.SubmittedByUserId == id && r.IsOpen && r.Kind == FixNear.Domain.Enums.RequestKind.TechnicianSpecialization)
                .Select(r => (int?)r.PartnerRequestId).FirstOrDefaultAsync();
            var selected = model.ServiceIds;
            model.Services = await db.Service.AsNoTracking().Where(s => s.IsActive || selected.Contains(s.ServiceId)).OrderBy(s => s.ServiceName).Select(s => new ProfileServiceChoice(s.ServiceId, s.ServiceName, s.IsActive)).ToListAsync();
        }
        return model;
    }
    [HttpGet] public async Task<IActionResult> Index() { var model = await LoadAsync(); return model is null ? NotFound() : View(model); }
    [HttpGet, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "1,2,3")]
    public async Task<IActionResult> Edit() { var model = await LoadAsync(); return model is null ? NotFound() : View(model); }
    // Chỉ cập nhật thông tin cá nhân của chính tài khoản quản lý/đối tác.
    [HttpPost, ValidateAntiForgeryToken]
    [Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "2")]
    public async Task<IActionResult> EditManager([FromBody] ManagerProfileEditInput input)
    {
        if (!int.TryParse(User.FindFirstValue(ClaimTypes.NameIdentifier), out var id))
            return Forbid();

        if (input is null || !ModelState.IsValid || string.IsNullOrWhiteSpace(input.FullName) ||
            input.FullName.Trim().Length < 3 || input.DateOfBirth > DateOnly.FromDateTime(DateTime.UtcNow.AddHours(7)) ||
            (input.Gender.HasValue && input.Gender.Value is not (0 or 1)))
            return BadRequest(new { message = "Thông tin cá nhân không hợp lệ." });

        var user = await db.User.SingleOrDefaultAsync(u => u.UserId == id && u.RoleType == 2 && u.Status == 1);
        if (user is null) return NotFound();

        user.FullName = input.FullName.Trim();
        user.DateOfBirth = input.DateOfBirth;
        user.Gender = input.Gender.HasValue ? input.Gender.Value == 1 : null;
        await db.SaveChangesAsync();
        return Ok(new { message = "Đã cập nhật thông tin cá nhân." });
    }

    [HttpGet, Authorize(AuthenticationSchemes = WebAuthentication.Scheme, Roles = "3")]
    public async Task<IActionResult> Specializations() { var model = await LoadAsync(); return model is null ? NotFound() : View(model); }
    [HttpGet] public IActionResult Security(string id = "password") => id is "password" or "email" or "phone" ? View(model: id) : NotFound();
}
