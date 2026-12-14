using FixNear.Features.Notifications.Services;
using FixNear.Infrastructure.Middleware;
using Microsoft.AspNetCore.RateLimiting;
using FixNear.Web.Security;

using FixNear.Features.Messaging.Hubs;
using FixNear.Infrastructure.Configurations;
using FixNear.Infrastructure.DependencyInjection;

var createAdmin = args.Contains("--create-admin");
var builder = WebApplication.CreateBuilder(args.Where(a => a != "--create-admin").ToArray());

if (!createAdmin && (builder.Configuration["Jwt:Key"]?.Length ?? 0) < 32)
    throw new InvalidOperationException("Configure Jwt:Key with at least 32 random characters via user secrets or environment variables.");

// 1. Register Services
builder.Services.AddFixNearServices(builder.Configuration);

// 2. Register Authentication & Authorization
builder.Services.AddJwtAuthentication(builder.Configuration);
builder.Services.AddFixNearWeb();

// 3. Register Swagger
builder.Services.AddFixNearSwagger();

// 4. Register Controllers
builder.Services.AddScoped<FixNear.Features.Partners.Services.ClosedShopFilter>();
builder.Services.AddControllersWithViews(o => o.Filters.AddService<FixNear.Features.Partners.Services.ClosedShopFilter>());

// 5. Chat
builder.Services.AddSignalR();
builder.Services.AddHttpClient("fcm", c => c.Timeout=TimeSpan.FromSeconds(20));
builder.Services.AddHostedService<FcmPushWorker>();
builder.Services.AddHostedService<OverdueScheduleWorker>();

builder.Services.AddScoped<FixNear.Features.Partners.Services.PartnerWorkflowService>();
builder.Services.AddRateLimiter(options => { options.RejectionStatusCode = 429;
    // Chatbot: giới hạn lượt tạo/gửi theo IP, không xếp hàng để tránh vượt quota Gemini.
    options.AddPolicy("chatbot-write", context =>
        System.Threading.RateLimiting.RateLimitPartition.GetFixedWindowLimiter(
            context.Connection.RemoteIpAddress?.ToString() ?? "unknown", _ =>
                new System.Threading.RateLimiting.FixedWindowRateLimiterOptions
                { PermitLimit = 8, Window = TimeSpan.FromMinutes(1), QueueLimit = 0 }));
    // Chặn việc gọi gợi ý/AI liên tục trong cả Web và REST API.
    options.AddPolicy("service-suggestion", context =>
        System.Threading.RateLimiting.RateLimitPartition.GetFixedWindowLimiter(
            context.Connection.RemoteIpAddress?.ToString() ?? "unknown", _ =>
                new System.Threading.RateLimiting.FixedWindowRateLimiterOptions
                { PermitLimit = 15, Window = TimeSpan.FromMinutes(1), QueueLimit = 0 })); options.AddPolicy("manager-activation", context =>
    System.Threading.RateLimiting.RateLimitPartition.GetFixedWindowLimiter(context.Connection.RemoteIpAddress?.ToString() ?? "unknown", _ => new System.Threading.RateLimiting.FixedWindowRateLimiterOptions { PermitLimit = 10, Window = TimeSpan.FromMinutes(5), QueueLimit = 0 })); options.AddPolicy("session-refresh", context => System.Threading.RateLimiting.RateLimitPartition.GetFixedWindowLimiter(context.Connection.RemoteIpAddress?.ToString() ?? "unknown", _ => new System.Threading.RateLimiting.FixedWindowRateLimiterOptions { PermitLimit = 30, Window = TimeSpan.FromMinutes(5), QueueLimit = 0 })); options.AddPolicy("avatar-upload", context =>
    System.Threading.RateLimiting.RateLimitPartition.GetFixedWindowLimiter(context.Connection.RemoteIpAddress?.ToString() ?? "unknown", _ => new System.Threading.RateLimiting.FixedWindowRateLimiterOptions { PermitLimit = 20, Window = TimeSpan.FromMinutes(5), QueueLimit = 0 })); });
var app = builder.Build();

if (createAdmin)
{
    await AdminProvisioning.RunAsync(app.Services);
    return;
}

// 6. Configure Middleware
if (app.Environment.IsDevelopment())
{
    app.UseSwagger();
    app.UseSwaggerUI();
}
else
{
    app.UseExceptionHandler("/Home/Error");
    app.UseHsts();
}

app.UseHttpsRedirection();

app.UseRouting();
app.UseRateLimiter();

app.Use((HttpContext context, Func<Task> next) => WebAuthentication.BridgeAsync(context, next));
app.UseAuthentication();
app.Use((HttpContext context, Func<Task> next) => WebAuthentication.PopulateWebPrincipalAsync(context, next));
app.UseMiddleware<ActivityAuditMiddleware>();
app.UseAuthorization();

app.MapStaticAssets();

app.MapControllerRoute(name: "areas", pattern: "{area:exists}/{controller=Dashboard}/{action=Index}/{id?}");

app.MapControllerRoute(
    name: "default",
    pattern: "{controller=Home}/{action=Index}/{id?}")
    .WithStaticAssets();

app.MapControllers();

app.MapHub<ChatHub>("/hubs/chat");

app.Run();
