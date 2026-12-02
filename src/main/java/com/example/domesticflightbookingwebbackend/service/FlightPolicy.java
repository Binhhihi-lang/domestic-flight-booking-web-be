package com.example.domesticflightbookingwebbackend.service;

/**
 * Hằng số chính sách vận hành chuyến bay dùng chung cho FlightService và DashboardService.
 */
public final class FlightPolicy {

    /** Tỷ lệ lấp đầy tối thiểu (%) của chuyến gốc để được mở chuyến bay bổ sung. */
    public static final int SUPPLEMENTARY_MIN_OCCUPANCY_PERCENT = 95;

    /** Thời gian bay tối đa (phút) cho một chuyến nội địa — vượt quá bị chặn. */
    public static final long MAX_FLIGHT_MINUTES = 240;

    private FlightPolicy() {
    }

    /** Tỷ lệ lấp đầy (%) = (tổng ghế - ghế trống) / tổng ghế. Chuyến chưa sinh tồn ghế trả 0. */
    public static double occupancyPercent(long totalSeats, long availableSeats) {
        if (totalSeats <= 0) {
            return 0d;
        }
        long occupied = Math.max(0L, totalSeats - Math.max(0L, availableSeats));
        return occupied * 100d / totalSeats;
    }

    /** {@code true} khi tỷ lệ lấp đầy đạt ngưỡng mở chuyến bổ sung (so sánh số nguyên, không sai số). */
    public static boolean meetsSupplementaryThreshold(long totalSeats, long availableSeats) {
        if (totalSeats <= 0) {
            return false;
        }
        long occupied = Math.max(0L, totalSeats - Math.max(0L, availableSeats));
        return occupied * 100L >= totalSeats * SUPPLEMENTARY_MIN_OCCUPANCY_PERCENT;
    }
}
