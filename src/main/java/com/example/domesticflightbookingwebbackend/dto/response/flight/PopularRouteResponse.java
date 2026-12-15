package com.example.domesticflightbookingwebbackend.dto.response.flight;

import java.math.BigDecimal;

/**
 * Một tuyến bay phổ biến cho khối "Tuyến bay phổ biến" ở trang chủ
 * ({@code GET /api/public/flights/popular-routes}).
 *
 * <p>Giá là mức thấp nhất trong các chuyến đang mở bán của tuyến, tính bằng
 * {@code base_fare + tax_fee} (giá người lớn), đã gồm thuế phí — không hardcode ở client.
 */
public record PopularRouteResponse(
        String departureAirportCode,
        String departureCityName,
        String arrivalAirportCode,
        String arrivalCityName,
        String imageUrl,
        BigDecimal lowestAdultPrice,
        long flightCount,
        long airlineCount,
        Integer durationMinutes
) {
}
