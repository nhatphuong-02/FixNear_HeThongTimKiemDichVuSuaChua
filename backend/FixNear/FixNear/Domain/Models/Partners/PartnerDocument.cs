using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace FixNear.Domain.Models.Partners;

[Table("PartnerDocument")]
public sealed class PartnerDocument
{
    public int PartnerDocumentId { get; set; }
    public int PartnerRequestId { get; set; }
    public int UploadedByUserId { get; set; }
    [MaxLength(40)] public string DocumentType { get; set; } = "";
    [MaxLength(255)] public string FileName { get; set; } = "";
    [MaxLength(100)] public string ContentType { get; set; } = "";
    public byte[] Content { get; set; } = [];
    public DateTime CreatedAt { get; set; }
}
