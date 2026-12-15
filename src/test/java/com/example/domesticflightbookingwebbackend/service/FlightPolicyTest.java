package com.example.domesticflightbookingwebbackend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Unit test hàm tính tỷ lệ lấp đầy & ngưỡng mở chuyến bổ sung (kiểm thử biên). */
@DisplayName("FlightPolicy — Chính sách tỷ lệ lấp đầy và ngưỡng mở chuyến bay bổ sung")
class FlightPolicyTest {

    @ParameterizedTest
    @DisplayName("occupancyPercent: tính đúng tỷ lệ lấp đầy với các giá trị biên tổng ghế và ghế trống")
    @CsvSource({
            "0, 0, 0.0",
            "-10, 0, 0.0",
            "100, 100, 0.0",
            "100, 5, 95.0",
            "100, 0, 100.0",
            "100, -5, 100.0",
            "100, 120, 0.0",
            "200, 10, 95.0"
    })
    void occupancyPercent_voiGiaTriBien_tinhDungTyLeLapDay(long totalSeats, long availableSeats, double expected) {
        // Act
        double actual = FlightPolicy.occupancyPercent(totalSeats, availableSeats);

        // Assert
        assertThat(actual).isCloseTo(expected, within(0.001));
    }

    @ParameterizedTest
    @DisplayName("meetsSupplementaryThreshold: kiểm tra đúng ngưỡng biên 95% để mở chuyến bổ sung")
    @CsvSource({
            "0, 0, false",
            "-1, 0, false",
            "100, 5, true",
            "100, 6, false",
            "20, 1, true",
            "20, 2, false",
            "100, 0, true",
            "100, -1, true"
    })
    void meetsSupplementaryThreshold_kiemTraBien95PhanTram_traVeKetQuaDung(
            long totalSeats, long availableSeats, boolean expected) {
        // Act
        boolean actual = FlightPolicy.meetsSupplementaryThreshold(totalSeats, availableSeats);

        // Assert
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    @DisplayName("Hằng số chính sách giữ đúng ngưỡng 95% và thời gian bay nội địa tối đa 240 phút")
    void hangSoChinhSach_khiDocGiaTriMacDinh_traVe95PhanTramVa240Phut() {
        assertThat(FlightPolicy.SUPPLEMENTARY_MIN_OCCUPANCY_PERCENT).isEqualTo(95);
        assertThat(FlightPolicy.MAX_FLIGHT_MINUTES).isEqualTo(240L);
    }
}
