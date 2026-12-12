namespace FixNear.Features.Partners.DTOs;

public sealed class SpecializationChangeDto
{
    public List<int> ServiceIds { get; set; } = new();
    public int? ExperienceYears { get; set; }
    public string? Introduction { get; set; }
    public List<IFormFile> Evidence { get; set; } = new();
}
