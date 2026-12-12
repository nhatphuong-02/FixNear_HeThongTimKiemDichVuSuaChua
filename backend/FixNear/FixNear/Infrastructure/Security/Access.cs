using FixNear.Domain.Enums;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;
using System.Security.Claims;
namespace FixNear.Infrastructure.Security;
public static class Access
{
    public static int UserId(this ClaimsPrincipal user) => int.Parse(user.FindFirstValue(ClaimTypes.NameIdentifier)!);
    public static IQueryable<Domain.Models.Shops.ShopMember> Shops(FixNearDbContext db, int uid) => db.ShopMember.Where(m=>m.Manager.UserId==uid && m.Manager.User.Status==1 && m.LeftAt==null && m.Status==ShopMemberStatus.Active && (m.ShopRole==ShopRole.Owner||m.ShopRole==ShopRole.Manager));
    public static Task<bool> CanOperate(FixNearDbContext db,int uid,int shopId) => Shops(db,uid).AnyAsync(m=>m.ShopId==shopId && m.Shop.IsVerified && (m.Shop.Status==1||m.Shop.Status==2));
    public static async Task Notify(FixNearDbContext db, IEnumerable<int> users, string title, string body, int? refType = null, int? refId = null)
    {
        var ids=users.Distinct().ToArray(); if(ids.Length==0)return;
        var n=new Domain.Models.Notifications.Notification{Title=title,Body=body,RefType=refType,RefId=refId,CreatedAt=DateTime.UtcNow};
        foreach(var id in ids)n.UserNotification.Add(new Domain.Models.Notifications.UserNotification{UserId=id,CreatedAt=n.CreatedAt});
        db.Notification.Add(n);
        await Task.CompletedTask;
    }
    public static Task<List<int>> ShopUsers(FixNearDbContext db,int shopId) => db.ShopMember.Where(m=>m.ShopId==shopId && m.LeftAt==null && m.Status==ShopMemberStatus.Active && (m.ShopRole==ShopRole.Owner||m.ShopRole==ShopRole.Manager) && m.Manager.User.Status==1).Select(m=>m.Manager.UserId).Distinct().ToListAsync();
    public static (int,int) Page(int page,int size)=>(Math.Clamp(page,1,100000),Math.Clamp(size,1,100));
}
