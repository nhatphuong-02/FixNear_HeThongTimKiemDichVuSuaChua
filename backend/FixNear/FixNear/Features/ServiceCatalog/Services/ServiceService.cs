using FixNear.Features.ServiceCatalog.DTOs;
using FixNear.Domain.Enums;
using FixNear.Infrastructure.AI;
using FixNear.Features.ServiceCatalog.Interfaces;
using FixNear.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FixNear.Features.ServiceCatalog.Services
{
    public class ServiceService : IServiceService
    {
        private readonly FixNearDbContext _context;

        private readonly ServiceSuggestionAiClient _ai;

        public ServiceService(FixNearDbContext context, ServiceSuggestionAiClient ai)
        {
            _context = context;
            _ai = ai;
        }

        // Lấy danh sách dịch vụ đang hoạt động
        public async Task<List<ServiceResponseDto>> GetServicesAsync()
        {
            return await _context.Service
                .AsNoTracking()
                .Where(s => s.IsActive && s.Category.IsActive)
                .OrderBy(s => s.ServiceName)
                .Select(s => new ServiceResponseDto
                {
                    ServiceId = s.ServiceId,
                    CategoryId = s.CategoryId,
                    CategoryName = s.Category.CategoryName,
                    ServiceName = s.ServiceName,
                    Description = s.Description
                })
                .ToListAsync();
        }

        // Lấy chi tiết một dịch vụ
        public async Task<ServiceDetailDto> GetServiceByIdAsync(int serviceId)
        {
            var service = await _context.Service
                .AsNoTracking()
                .Where(s =>
                    s.ServiceId == serviceId &&
                    s.IsActive &&
                    s.Category.IsActive)
                .Select(s => new ServiceDetailDto
                {
                    ServiceId = s.ServiceId,
                    ServiceName = s.ServiceName,
                    Description = s.Description,
                    CategoryId = s.CategoryId,
                    CategoryName = s.Category.CategoryName
                })
                .FirstOrDefaultAsync();

            if (service == null)
                throw new KeyNotFoundException("Không tìm thấy dịch vụ");

            return service;
        }
        // Dự đoán dịch vụ từ mô tả; dữ liệu trả về luôn được lấy từ DB.
        // AI chỉ thay đổi thứ tự gợi ý, không tạo dịch vụ/giá mới.
        public async Task<ServiceSuggestionResponseDto> SuggestAsync(
            ServiceSuggestionRequestDto request, CancellationToken cancellationToken = default)
        {
            var normalized = ServiceSuggestionRanking.Normalize(request.Query);
            if (normalized.Length < 2)
                return new() { Message = "Vui lòng mô tả rõ tình trạng thiết bị." };

            var candidates = await _context.Service.AsNoTracking()
                .Where(s => s.IsActive && s.Category.IsActive &&
                    (!request.CategoryId.HasValue || s.CategoryId == request.CategoryId.Value))
                .OrderBy(s => s.ServiceId)
                .Select(s => new ServiceSuggestionDto
                {
                    ServiceId = s.ServiceId,
                    CategoryId = s.CategoryId,
                    CategoryName = s.Category.CategoryName,
                    ServiceName = s.ServiceName,
                    Description = s.Description,
                    MatchingShopCount = _context.ShopService.Where(ss => ss.ServiceId == s.ServiceId &&
                        ss.IsActive && ss.Shop.IsVerified && ss.Shop.Status == (int)ShopStatus.Active)
                        .Select(ss => ss.ShopId).Distinct().Count()
                }).ToListAsync(cancellationToken);

            var ranked = candidates.Select(s => new { Service = s, Score = ServiceSuggestionRanking.Score(normalized, s) })
                .OrderByDescending(s => s.Score).ThenByDescending(s => s.Service.MatchingShopCount)
                .ThenBy(s => s.Service.ServiceId).ToList();
            var local = ranked.Where(s => s.Score >= 8).Take(5).Select(s => s.Service).ToList();
            var result = new ServiceSuggestionResponseDto();

            if (request.UseAi)
            {
                // Giới hạn danh mục gửi ra ngoài để kiểm soát token; không gửi thông tin người dùng khác.
                var shortlist = ranked.Take(80).Select(s => s.Service).ToList();
                var ids = await _ai.RankAsync(request.Query.Trim(), shortlist, cancellationToken);
                if (ids.Count > 0)
                {
                    var lookup = shortlist.ToDictionary(s => s.ServiceId);
                    result.Source = "ai";
                    result.Suggestions = ids.Select(id => lookup[id]).ToList();
                }
            }
            if (result.Source == "rules") result.Suggestions = local;

            foreach (var suggestion in result.Suggestions)
                suggestion.Reason = result.Source == "ai"
                    ? "AI gợi ý từ mô tả và danh mục dịch vụ hiện có."
                    : "Tên hoặc triệu chứng phù hợp với mô tả tìm kiếm.";
            result.Message = result.Suggestions.Count == 0
                ? "Chưa tìm thấy dịch vụ phù hợp. Hãy mô tả rõ thiết bị hoặc chọn danh mục khác."
                : "Đây là dịch vụ gợi ý, không phải kết luận chẩn đoán. Kỹ thuật viên cần kiểm tra thực tế.";
            return result;
        }
    }
}
