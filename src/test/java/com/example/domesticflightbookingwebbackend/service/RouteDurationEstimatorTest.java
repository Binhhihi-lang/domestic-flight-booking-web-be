package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.Airport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit test ước lượng thời gian bay và ngưỡng cảnh báo theo chặng nội địa. */
@DisplayName("RouteDurationEstimator — Ước lượng thời gian bay và ngưỡng cảnh báo")
class RouteDurationEstimatorTest {

    private final RouteDurationEstimator estimator = new RouteDurationEstimator();

    @ParameterizedTest
    @DisplayName("estimateMinutes: ước lượng thời gian bay hợp lệ từ bảng tọa độ IATA chuẩn")
    @CsvSource({
            "HAN, SGN",
            "SGN, HAN",
            "HAN, DAD",
            "SGN, PQC",
            " han , sgn "
    })
    void estimateMinutes_maIataChuan_traVeThoiGianBayHopLe(String depCode, String arrCode) {
        // Arrange
        Airport dep = airportWithCode(depCode);
        Airport arr = airportWithCode(arrCode);

        // Act
        Optional<Integer> minutes = estimator.estimateMinutes(dep, arr);

        // Assert
        assertThat(minutes).isPresent();
        assertThat(minutes.get()).isBetween(30, (int) FlightPolicy.MAX_FLIGHT_MINUTES);
    }

    @Test
    @DisplayName("estimateMinutes: đối xứng hai chiều đi và về trả về cùng thời gian dự kiến")
    void estimateMinutes_haiChieuNguocNhau_traVeCungThoiGian() {
        // Arrange
        Airport han = airportWithCode("HAN");
        Airport sgn = airportWithCode("SGN");

        // Act
        Optional<Integer> hanToSgn = estimator.estimateMinutes(han, sgn);
        Optional<Integer> sgnToHan = estimator.estimateMinutes(sgn, han);

        // Assert
        assertThat(hanToSgn).isPresent().isEqualTo(sgnToHan);
    }

    @Test
    @DisplayName("estimateMinutes: ưu tiên tọa độ lưu trong database thay cho bảng fallback IATA")
    void estimateMinutes_coToaDoTrongDatabase_uuTienToaDoDatabaseHonIata() {
        // Arrange: đặt tọa độ sát nhau dù mã là HAN/SGN
        Airport dep = airportWithCoords("HAN", 21.0000, 105.8000);
        Airport arr = airportWithCoords("SGN", 21.0500, 105.8500);

        // Act
        Optional<Integer> minutes = estimator.estimateMinutes(dep, arr);

        // Assert: khoảng cách ~7.6 km -> ~36 phút (thay vì ~126 phút của HAN-SGN)
        assertThat(minutes).isPresent();
        assertThat(minutes.get()).isBetween(30, 45);
    }

    @Test
    @DisplayName("estimateMinutes: thiếu sân bay hoặc mã IATA lạ không có tọa độ trả về Optional rỗng")
    void estimateMinutes_thieuSanBayHoacMaLaKhongToaDo_traVeEmpty() {
        Airport han = airportWithCode("HAN");
        Airport unknown = airportWithCode("XYZ");

        assertThat(estimator.estimateMinutes(null, han)).isEmpty();
        assertThat(estimator.estimateMinutes(han, null)).isEmpty();
        assertThat(estimator.estimateMinutes(han, unknown)).isEmpty();
        assertThat(estimator.estimateMinutes(han, airportWithCode(null))).isEmpty();
    }

    @ParameterizedTest
    @DisplayName("warnMinutes: nhân hệ số cảnh báo 1.3 và chặn tối đa tại trần 240 phút")
    @CsvSource({
            "100, 130",
            "120, 156",
            "200, 240",
            "240, 240"
    })
    void warnMinutes_nhanHeSoCanhBao_chanTaiTran240Phut(int expectedMinutes, int expectedWarn) {
        // Act & Assert
        assertThat(estimator.warnMinutes(expectedMinutes)).isEqualTo(expectedWarn);
    }

    private Airport airportWithCode(String code) {
        Airport airport = new Airport();
        airport.setAirportCode(code);
        return airport;
    }

    private Airport airportWithCoords(String code, double lat, double lon) {
        Airport airport = new Airport();
        airport.setAirportCode(code);
        airport.setLatitude(BigDecimal.valueOf(lat));
        airport.setLongitude(BigDecimal.valueOf(lon));
        return airport;
    }
}
