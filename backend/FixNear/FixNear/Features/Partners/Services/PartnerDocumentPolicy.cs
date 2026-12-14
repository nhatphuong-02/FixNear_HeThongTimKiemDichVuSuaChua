using FixNear.Domain.Enums;

namespace FixNear.Features.Partners.Services;

public static class PartnerDocumentPolicy
{
    public static bool Allows(RequestKind kind, string type) => kind switch
    {
        RequestKind.TechnicianVerification or RequestKind.TechnicianSpecialization =>
            type is "identity" or "qualification" or "experience" or "other",
        RequestKind.ShopVerification =>
            type is "identity" or "business_license" or "shop_photo" or "authorization" or "other",
        RequestKind.Transfer =>
            type is "identity" or "business_license" or "shop_photo" or "transfer_agreement" or "authorization" or "other",
        RequestKind.Closure => type is "identity" or "business_license" or "shop_photo" or "authorization" or "other",
        _ => false
    };
}
