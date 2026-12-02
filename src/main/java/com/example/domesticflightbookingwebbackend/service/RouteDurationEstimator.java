package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.Airport;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Ước tính thời gian bay theo chặng từ khoảng cách đường chim bay giữa 2 sân bay.
 * Ưu tiên tọa độ trong bảng {@code airports}; thiếu thì dùng tọa độ chuẩn theo mã IATA.
 */
@Component
public class RouteDurationEstimator {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double CRUISE_KM_PER_HOUR = 750.0;
    private static final int TAXI_AND_CLIMB_MINUTES = 35;
    private static final double WARN_FACTOR = 1.3;

    private static final Map<String, double[]> FALLBACK_COORDINATES = Map.ofEntries(
            Map.entry("HAN", new double[]{21.2212, 105.8072}),
            Map.entry("SGN", new double[]{10.8188, 106.6520}),
            Map.entry("DAD", new double[]{16.0439, 108.1990}),
            Map.entry("HPH", new double[]{20.8194, 106.7248}),
            Map.entry("HUI", new double[]{16.4015, 107.7026}),
            Map.entry("CXR", new double[]{12.2275, 109.1920}),
            Map.entry("DLI", new double[]{11.7500, 108.3672}),
            Map.entry("VCA", new double[]{10.0851, 105.7119}),
            Map.entry("PQC", new double[]{10.1698, 103.9931}),
            Map.entry("BMV", new double[]{12.6683, 108.1203}),
            Map.entry("VII", new double[]{18.7376, 105.6708}),
            Map.entry("THD", new double[]{19.9017, 105.4678}));

    /** Thời gian bay dự kiến (phút), rỗng nếu thiếu tọa độ một trong hai sân bay. */
    public Optional<Integer> estimateMinutes(Airport departure, Airport arrival) {
        double[] dep = coordinates(departure);
        double[] arr = coordinates(arrival);
        if (dep == null || arr == null) {
            return Optional.empty();
        }
        double distanceKm = haversineKm(dep[0], dep[1], arr[0], arr[1]);
        long minutes = Math.round(TAXI_AND_CLIMB_MINUTES + distanceKm / CRUISE_KM_PER_HOUR * 60.0);
        return Optional.of((int) Math.max(30L, minutes));
    }

    /** Ngưỡng cảnh báo (phút): dự kiến × 1,3 nhưng không vượt mức chặn cứng. */
    public int warnMinutes(int expectedMinutes) {
        long warn = Math.round(expectedMinutes * WARN_FACTOR);
        return (int) Math.min(warn, FlightPolicy.MAX_FLIGHT_MINUTES);
    }

    private double[] coordinates(Airport airport) {
        if (airport == null) {
            return null;
        }
        BigDecimal lat = airport.getLatitude();
        BigDecimal lon = airport.getLongitude();
        if (lat != null && lon != null) {
            return new double[]{lat.doubleValue(), lon.doubleValue()};
        }
        String code = airport.getAirportCode();
        return code == null ? null : FALLBACK_COORDINATES.get(code.trim().toUpperCase());
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
