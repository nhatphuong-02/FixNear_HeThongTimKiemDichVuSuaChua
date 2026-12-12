using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using FixNear.Infrastructure.Security;
using Microsoft.AspNetCore.Antiforgery;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Authentication.Cookies;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Web.Security;

public static class WebAuthentication
{
    public const string Scheme = "FixNearWeb";
    public static IServiceCollection AddFixNearWeb(this IServiceCollection services)
    {
        // JWT remains the default authentication scheme for existing API clients.
        services.AddAuthentication().AddCookie(Scheme, options =>
        {
            options.Cookie.Name = "FixNear.Web";
            options.Cookie.HttpOnly = true;
            options.Cookie.SameSite = SameSiteMode.Lax;
            options.Cookie.SecurePolicy = CookieSecurePolicy.SameAsRequest;
            options.LoginPath = "/Account/Login";
            options.AccessDeniedPath = "/Account/Denied";
            options.ExpireTimeSpan = TimeSpan.FromHours(8);
            options.SlidingExpiration = false;
            options.Events.OnValidatePrincipal = async ctx =>
            {
                var id = ctx.Principal?.FindFirstValue(ClaimTypes.NameIdentifier);
                var role = ctx.Principal?.FindFirstValue(ClaimTypes.Role);
                var db = ctx.HttpContext.RequestServices.GetRequiredService<FixNearDbContext>();
                if (!int.TryParse(id, out var uid) || !int.TryParse(role, out var r))
                { ctx.RejectPrincipal(); await ctx.HttpContext.SignOutAsync(Scheme); return; }
                var account = await db.User.AsNoTracking().Where(u => u.UserId == uid && u.RoleType == r && u.Status == 1).Select(u => new { u.FullName, u.PasswordHash, IsPartner=u.ManagerProfile!=null && u.ManagerProfile.IsPartner }).SingleOrDefaultAsync();
                var sessionHash=ctx.Principal?.FindFirstValue("fixnear_session");
                var fingerprint=account==null?null:TokenHash.Compute(account.PasswordHash);
                var validSession=account!=null && sessionHash!=null && await db.RefreshSessions.AsNoTracking().AnyAsync(s=>s.UserId==uid && s.TokenHash==sessionHash && s.RevokedAt==null && s.ExpiresAt>DateTime.UtcNow && s.RoleType==r && s.PasswordFingerprint==fingerprint);
                if (!validSession || account is null) { ctx.RejectPrincipal(); await ctx.HttpContext.SignOutAsync(Scheme); return; }
                if (ctx.Principal?.Identity is ClaimsIdentity identity && (identity.Name != account.FullName || identity.FindFirst("fixnear_partner")?.Value != (account.IsPartner ? "true" : "false")))
                {
                    var name = identity.FindFirst(ClaimTypes.Name);
                    if (name is not null) identity.RemoveClaim(name);
                    identity.AddClaim(new Claim(ClaimTypes.Name, account.FullName));
                    var partner=identity.FindFirst("fixnear_partner"); if(partner!=null)identity.RemoveClaim(partner); identity.AddClaim(new Claim("fixnear_partner",account.IsPartner?"true":"false"));
                    ctx.ReplacePrincipal(ctx.Principal);
                    ctx.ShouldRenew = true;
                }
            };
        });
        services.AddAntiforgery(o => o.HeaderName = "X-FixNear-CSRF");
        services.AddScoped<FixNear.Web.Services.WebOperationCatalog>();
        return services;
    }

    // Set the cookie principal only on MVC requests, so public layout forms also receive
    // antiforgery tokens bound to the logged-in identity. API and SignalR stay JWT-only.
    public static async Task PopulateWebPrincipalAsync(HttpContext context, Func<Task> next)
    {
        if (context.GetEndpoint()?.Metadata.GetMetadata<Microsoft.AspNetCore.Mvc.Controllers.ControllerActionDescriptor>() is { } action &&
            !(action.ControllerTypeInfo.Namespace ?? "").StartsWith("FixNear.Features.", StringComparison.Ordinal))
        {
            var result = await context.AuthenticateAsync(Scheme);
            if (result.Succeeded && result.Principal is not null) context.User = result.Principal;
        }
        await next();
    }

    // Same-origin web requests opt in with a CSRF header. Never send JWT to JavaScript.
    // Existing API filters and resource-level ownership checks continue to run unchanged.
    public static async Task BridgeAsync(HttpContext context, Func<Task> next)
    {
        var request = context.Request;
        if (!request.Path.StartsWithSegments("/api") || !request.Headers.ContainsKey("X-FixNear-CSRF"))
        { await next(); return; }
        if (request.Headers.ContainsKey("Authorization"))
        { context.Response.StatusCode = 400; return; }
        var auth = await context.AuthenticateAsync(Scheme);
        if (!auth.Succeeded || auth.Principal is null)
        { context.Response.StatusCode = 401; return; }
        var previous = context.User;
        context.User = auth.Principal;
        try { await context.RequestServices.GetRequiredService<IAntiforgery>().ValidateRequestAsync(context); }
        catch (AntiforgeryValidationException) { context.Response.StatusCode = 400; return; }
        finally { context.User = previous; }
        var user = auth.Principal;
        var jwt = context.RequestServices.GetRequiredService<IJwtService>();
        request.Headers.Authorization = "Bearer " + jwt.GenerateToken(
            int.Parse(user.FindFirstValue(ClaimTypes.NameIdentifier)!), user.Identity?.Name ?? "", int.Parse(user.FindFirstValue(ClaimTypes.Role)!));
        context.Response.Headers.CacheControl = "no-store";
        await next();
    }
}
