namespace FixNear.Features.Partners.DTOs;

public sealed record SpecializationProposal(
    List<SpecializationChoice> Previous,
    List<SpecializationChoice> Proposed,
    int? ExperienceYears,
    string? Introduction);
