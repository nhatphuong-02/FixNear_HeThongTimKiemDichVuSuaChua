namespace FixNear.Web.ViewModels;

public sealed record AdminDirectoryField(string Label, string? Value);
public sealed record AdminDirectoryGroup(string Title, IReadOnlyList<AdminDirectoryField> Fields);
public sealed record AdminDirectoryPage(
    string Section,
    string Title,
    string Subtitle,
    IReadOnlyList<AdminDirectoryGroup> Groups,
    IReadOnlyList<string> Specializations,
    IReadOnlyList<AdminDirectoryRequest> Requests);
public sealed record AdminDirectoryRequest(int Id, string Kind, string State, DateTime CreatedAt);
