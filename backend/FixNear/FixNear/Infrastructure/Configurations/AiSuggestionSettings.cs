namespace FixNear.Infrastructure.Configurations;

public sealed class AiSuggestionSettings
{
    public bool Enabled { get; set; }
    public string? ApiKey { get; set; }
    public string? Model { get; set; }
}
