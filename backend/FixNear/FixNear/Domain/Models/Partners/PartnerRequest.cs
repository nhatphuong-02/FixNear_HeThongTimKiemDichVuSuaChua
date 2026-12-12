using FixNear.Domain.Enums;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Partners;

[Table("PartnerRequest")]
public sealed class PartnerRequest
{
    public int PartnerRequestId { get; set; }
    public RequestKind Kind { get; set; }
    public RequestState State { get; set; }
    public bool IsOpen { get; set; }
    public int? ShopId { get; set; }
    public int? TechnicianId { get; set; }
    public int SubmittedByUserId { get; set; }
    public int? RecipientUserId { get; set; }
    [MaxLength(255)] public string? RecipientEmail { get; set; }
    [MaxLength(2000)] public string? Reason { get; set; }
    // Snapshot chuyên môn trước và sau, chỉ công khai qua API chi tiết có phân quyền.
    [System.Text.Json.Serialization.JsonIgnore]
    public string? SpecializationProposalJson { get; set; }
    [MaxLength(2000)] public string? ReviewNote { get; set; }
    public int? ReviewedByUserId { get; set; }
    public int? PreviousShopStatus { get; set; }
    public DateTime CreatedAt { get; set; }
    public DateTime? AcceptedAt { get; set; }
    public DateTime? SubmittedAt { get; set; }
    public DateTime? ReviewedAt { get; set; }
    public DateTime? CompletedAt { get; set; }
}
