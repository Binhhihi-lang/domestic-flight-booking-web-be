package com.example.domesticflightbookingwebbackend.api;

import com.example.domesticflightbookingwebbackend.config.CustomAccessDeniedHandler;
import com.example.domesticflightbookingwebbackend.config.CustomJwtDecoder;
import com.example.domesticflightbookingwebbackend.config.JwtAuthenticationEntryPoint;
import com.example.domesticflightbookingwebbackend.config.SecurityConfig;
import com.example.domesticflightbookingwebbackend.controller.FlightSearchController;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightSearchResult;
import com.example.domesticflightbookingwebbackend.dto.response.flight.PricedFareResponse;
import com.example.domesticflightbookingwebbackend.entity.TripType;
import com.example.domesticflightbookingwebbackend.exception.GlobalExceptionHandler;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.repository.AirportRepository;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.FlightService;
import com.example.domesticflightbookingwebbackend.service.SeatInventoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm thử tích hợp HTTP cho API tìm kiếm & tra cứu chuyến bay công khai (/api/public/flights). */
@WebMvcTest(FlightSearchController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
@DisplayName("PublicFlightApiIntegration — Kiểm thử endpoint tìm kiếm chuyến bay công khai")
class PublicFlightApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FlightService flightService;

    @MockitoBean
    private SeatInventoryService seatInventoryService;

    @MockitoBean
    private AirportRepository airportRepository;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @DisplayName("GET /api/public/flights/search: truy cập công khai không cần token trả HTTP 200 và JSON snake_case")
    void search_khongCanToken_traVe200VaJsonSnakeCase() throws Exception {
        // Arrange
        LocalDate depDate = LocalDate.now().plusDays(5);
        FlightSearchResult item = new FlightSearchResult(
                55L,
                55L,
                "VN165",
                new FlightSearchResult.AirlineBrief(1L, "VN", "Vietnam Airlines", null),
                new FlightSearchResult.AircraftBrief(3L, "VN-A321", "Airbus A321", 180, "C"),
                new FlightSearchResult.AirportBrief(1L, "HAN", "Nội Bài", "HAN", "Hà Nội"),
                new FlightSearchResult.AirportBrief(2L, "SGN", "Tân Sơn Nhất", "SGN", "TP. Hồ Chí Minh"),
                LocalDateTime.of(depDate.getYear(), depDate.getMonth(), depDate.getDayOfMonth(), 8, 0),
                LocalDateTime.of(depDate.getYear(), depDate.getMonth(), depDate.getDayOfMonth(), 10, 5),
                125L,
                "SCHEDULED",
                "OPEN",
                null,
                new BigDecimal("1250000"),
                "VN_ECON_SAVER",
                "Phổ thông tiết kiệm",
                List.of(new PricedFareResponse(
                        10L, 2L, "VN_ECON_SAVER", "Phổ thông tiết kiệm", "ECONOMY",
                        new BigDecimal("1000000"), new BigDecimal("250000"),
                        new BigDecimal("1250000"), new BigDecimal("937500"), new BigDecimal("125000"),
                        "VND", 20L, false, 0, BigDecimal.ZERO, null)));
        when(flightService.search(eq(1L), eq(2L), eq(depDate), eq(1), eq(TripType.ONE_WAY)))
                .thenReturn(List.of(item));

        // Act & Assert
        mockMvc.perform(get("/api/public/flights/search")
                        .param("departure_airport_id", "1")
                        .param("arrival_airport_id", "2")
                        .param("departure_date", depDate.toString())
                        .param("adults", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].flight_number").value("VN165"))
                .andExpect(jsonPath("$.data[0].lowest_adult_price").value(1250000));
    }

    @Test
    @DisplayName("GET /api/public/flights/search: thiếu sân bay đi trả HTTP 400 với mã 1001")
    void search_thieuSanBayDi_traVe400Ma1001() throws Exception {
        mockMvc.perform(get("/api/public/flights/search")
                        .param("arrival_airport_id", "2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    @DisplayName("POST /api/public/flights/search: SecurityConfig chỉ mở GET công khai, POST không token bị chặn 401")
    void search_guiPostVaoVungPublicKhongToken_biChan401() throws Exception {
        mockMvc.perform(post("/api/public/flights/search"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("GET /api/public/flights/{id}: chuyến bay không tồn tại trả HTTP 404 với mã 1004")
    void getById_chuyenBayKhongTonTai_traVe404Ma1004() throws Exception {
        when(flightService.getPublicById(99999L))
                .thenThrow(new ResourceNotFoundException("Chuyến bay không tồn tại"));

        mockMvc.perform(get("/api/public/flights/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(1004));
    }
}
