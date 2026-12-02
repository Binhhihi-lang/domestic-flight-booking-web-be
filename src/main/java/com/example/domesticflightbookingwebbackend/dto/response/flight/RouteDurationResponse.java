package com.example.domesticflightbookingwebbackend.dto.response.flight;

/**
 * Thời gian bay dự kiến của một chặng — dùng để cảnh báo khi nhập giờ đến trên form chuyến bay.
 * {@code expectedMinutes}/{@code warnMinutes} là {@code null} khi chưa đủ dữ liệu tọa độ sân bay.
 */
public record RouteDurationResponse(
        Integer expectedMinutes,
        Integer warnMinutes,
        long maxMinutes
) {
}
