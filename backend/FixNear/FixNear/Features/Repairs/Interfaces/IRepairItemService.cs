using FixNear.Features.Repairs.DTOs;

namespace FixNear.Features.Repairs.Interfaces;

public interface IRepairItemService
{
    Task<CreateRepairItemResult> CreateAsync(
        CreateRepairItemDto dto);
}
