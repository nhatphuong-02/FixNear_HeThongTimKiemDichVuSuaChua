namespace FixNear.Features.Quotes.DTOs
{
    public class QuoteVersionListResponseDto
    {
        public int Page { get; set; }

        public int PageSize { get; set; }

        public int Total { get; set; }

        public List<QuoteVersionResponseDto> Items { get; set; } = new();
    }
}
