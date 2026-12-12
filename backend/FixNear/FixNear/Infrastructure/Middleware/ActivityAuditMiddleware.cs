using FixNear.Domain.Models.Audit;
using FixNear.Infrastructure.Persistence;
using Microsoft.AspNetCore.Mvc.Controllers;
using System.Security.Claims;
namespace FixNear.Infrastructure.Middleware;
// API/MVC mutations: metadata only. Never log request bodies, passwords, tokens or query strings.
public sealed class ActivityAuditMiddleware(RequestDelegate next,ILogger<ActivityAuditMiddleware> log)
{
    public async Task InvokeAsync(HttpContext context,IServiceScopeFactory scopes)
    {
        var descriptor=context.GetEndpoint()?.Metadata.GetMetadata<ControllerActionDescriptor>();
        if(descriptor==null||HttpMethods.IsGet(context.Request.Method)||HttpMethods.IsHead(context.Request.Method)||HttpMethods.IsOptions(context.Request.Method)){await next(context);return;}
        int status=500;
        try{await next(context);status=context.Response.StatusCode;}
        finally{try{using var scope=scopes.CreateScope();var db=scope.ServiceProvider.GetRequiredService<FixNearDbContext>();var actor=int.TryParse(context.User.FindFirstValue(ClaimTypes.NameIdentifier),out var id)?(int?)id:null;db.ActivityLogs.Add(new ActivityLog{ActorUserId=actor,Method=context.Request.Method[..Math.Min(context.Request.Method.Length,10)],Operation=OperationName(descriptor),StatusCode=status,TraceId=context.TraceIdentifier[..Math.Min(context.TraceIdentifier.Length,128)],CreatedAt=DateTime.UtcNow});await db.SaveChangesAsync(CancellationToken.None);}catch(Exception ex){log.LogWarning("Audit write failed: {Type}",ex.GetType().Name);}}
    }

    private static string OperationName(ControllerActionDescriptor descriptor) =>
        (descriptor.ControllerName, descriptor.ActionName) switch
        {
            ("Auth", "Refresh" or "Logout" or "LogoutAll") => "Session." + descriptor.ActionName,
            ("Notification", "RegisterDevice") => "PushDevices.Register",
            ("Notification", "UnregisterDevice") => "PushDevices.Unregister",
            ("Payment", "Confirm" or "ConfirmCash") => "PaymentConfirmation." + descriptor.ActionName,
            ("Shop", "UploadLogo") => "ShopMedia.Logo",
            ("Shop", "UploadImage") => "ShopMedia.Image",
            ("Shop", "DeleteLogo" or "DeleteImage") => "ShopMedia." + descriptor.ActionName,
            ("Warranties", "Set") => "WarrantyPolicies.Set",
            ("Warranties", "CreateRequest") => "Warranties.Create",
            ("Warranties", "Assign" or "Start" or "Complete" or "Resolve" or "Reject" or "Cancel" or "Inspect" or "ProposeSchedule" or "RespondSchedule" or "CancelSchedule" or "Feedback") => "WarrantyRequests." + descriptor.ActionName,
            _ => $"{descriptor.ControllerName}.{descriptor.ActionName}"
        };
}
