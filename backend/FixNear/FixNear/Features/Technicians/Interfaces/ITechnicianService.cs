using FixNear.Features.Technicians.DTOs;

namespace FixNear.Features.Technicians.Interfaces;

public interface ITechnicianService
{
    Task<TechnicianProfileResponseDto?>
        GetProfileAsync(int userId);

    Task<bool> UpdateProfileAsync(
        int userId,
        UpdateTechnicianProfileRequestDto request);

    // Cap nhat thong tin ca nhan
    Task<bool> UpdatePersonalInfoAsync(
        int userId,
        UpdateTechnicianPersonalInfoRequestDto request);

    Task<List<TechnicianShopSummaryDto>>
        GetMyShopsAsync(int userId);

    Task<List<TechnicianScheduleDto>>
        GetMySchedulesAsync(
            int userId,
            DateTime? from,
            DateTime? to);
}