using Microsoft.EntityFrameworkCore;
using System.Security.Claims;
using FixNear.Infrastructure.Persistence;
using System.Text;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.IdentityModel.Tokens;

namespace FixNear.Infrastructure.Configurations;

public static class JwtConfiguration
{
    public static IServiceCollection AddJwtAuthentication(
        this IServiceCollection services,
        IConfiguration configuration)
    {
        services.AddAuthentication(
            JwtBearerDefaults.AuthenticationScheme)
            .AddJwtBearer(options =>
            {
                options.TokenValidationParameters =
                    new TokenValidationParameters
                    {
                        ValidateIssuer = true,
                        ValidateAudience = true,
                        ValidateLifetime = true,
                        ValidateIssuerSigningKey = true,

                        ValidIssuer = configuration["Jwt:Issuer"],
                        ValidAudience = configuration["Jwt:Audience"],

                        IssuerSigningKey = new SymmetricSecurityKey(
                            Encoding.UTF8.GetBytes(
                                configuration["Jwt:Key"]!
                            )
                        )
                    };

                    options.Events =
                        new Microsoft.AspNetCore.Authentication.JwtBearer
                            .JwtBearerEvents
                    {
                        OnTokenValidated = async context =>
                        {
                            if (!int.TryParse(context.Principal?.FindFirstValue(ClaimTypes.NameIdentifier), out var id) ||
                                !int.TryParse(context.Principal?.FindFirstValue(ClaimTypes.Role), out var role) ||
                                !await context.HttpContext.RequestServices.GetRequiredService<FixNearDbContext>().User.AnyAsync(u => u.UserId == id && u.RoleType == role && u.Status == 1))
                                context.Fail("Account inactive or role changed");
                        },
                        OnMessageReceived = context =>
                        {
                            var accessToken =
                                context.Request.Query["access_token"];

                            var path = context.HttpContext.Request.Path;

                            if (!string.IsNullOrEmpty(accessToken) &&
                                path.StartsWithSegments("/hubs/chat"))
                            {
                                context.Token = accessToken;
                            }

                            return Task.CompletedTask;
                        }
                    };
    
            });

        services.AddAuthorization();

        return services;
    }
}
