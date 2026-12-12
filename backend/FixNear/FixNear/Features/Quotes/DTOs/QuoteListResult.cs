namespace FixNear.Features.Quotes.DTOs;

public sealed class QuoteListResult<T>
{
    public int StatusCode { get; set; }

    public string? Message { get; set; } = null;

    public int Total { get; set; } = 0;

    public IReadOnlyList<T>? Data { get; set; } = null;
}
