package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.config.PricingProperties;
import com.example.domesticflightbookingwebbackend.dto.request.flight.FlightFareRequest;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightFareResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.PricedFareResponse;
import com.example.domesticflightbookingwebbackend.entity.Airline;
import com.example.domesticflightbookingwebbackend.entity.FareClass;
import com.example.domesticflightbookingwebbackend.entity.FareRule;
import com.example.domesticflightbookingwebbackend.entity.Flight;
import com.example.domesticflightbookingwebbackend.entity.FlightFare;
import com.example.domesticflightbookingwebbackend.entity.SeatClass;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.mapper.FlightFareMapper;
import com.example.domesticflightbookingwebbackend.repository.FareClassRepository;
import com.example.domesticflightbookingwebbackend.repository.FareRuleRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightFareRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightSeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("FlightFareService — Bảng giá vé 3 đối tượng, kiểm tra chồng lấn và làm tròn")
class FlightFareServiceTest {

    private FlightFareRepository flightFareRepository;
    private FlightRepository flightRepository;
    private FareClassRepository fareClassRepository;
    private FareRuleRepository fareRuleRepository;
    private FlightSeatRepository flightSeatRepository;
    private FlightFareService service;

    @BeforeEach
    void setUp() {
        flightFareRepository = mock(FlightFareRepository.class);
        flightRepository = mock(FlightRepository.class);
        fareClassRepository = mock(FareClassRepository.class);
        fareRuleRepository = mock(FareRuleRepository.class);
        flightSeatRepository = mock(FlightSeatRepository.class);

        PricingProperties pricingProperties = new PricingProperties();
        pricingProperties.setChildFarePercent(75);
        pricingProperties.setInfantFarePercent(10);

        service = new FlightFareService(
                flightFareRepository,
                flightRepository,
                fareClassRepository,
                fareRuleRepository,
                flightSeatRepository,
                pricingProperties,
                new FlightFareMapper());
    }

    @Test
    @DisplayName("create: tính đúng giá Adult (100%), Child (75%) và Infant (10%)")
    void create_duLieuHopLe_tinhDungGiaAdultChild75Infant10() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_SAVER", SeatClass.ECONOMY, 1L, "VN");

        when(flightRepository.findById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(flightFareRepository.existsOverlappingFare(any(), any(), any(), any(), any())).thenReturn(false);
        when(flightFareRepository.save(any(FlightFare.class))).thenAnswer(inv -> {
            FlightFare ff = inv.getArgument(0);
            ff.setId(100L);
            return ff;
        });

        FlightFareResponse res = service.create(new FlightFareRequest(
                55L, 2L,
                new BigDecimal("760000"),
                new BigDecimal("130000"),
                "VND",
                LocalDateTime.of(2026, 11, 1, 0, 0),
                null));

        assertThat(res.id()).isEqualTo(100L);
        assertThat(res.adultPrice()).isEqualByComparingTo("890000.00");
        assertThat(res.childPrice()).isEqualByComparingTo("667500.00");
        assertThat(res.infantPrice()).isEqualByComparingTo("89000.00");
    }

    @Test
    @DisplayName("create: từ chối tạo giá vé khi khoảng hiệu lực bị chồng lấn (1006)")
    void create_trungKhoangHieuLuc_nem1006() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_SAVER", SeatClass.ECONOMY, 1L, "VN");

        when(flightRepository.findById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(flightFareRepository.existsOverlappingFare(any(), any(), any(), any(), any())).thenReturn(true);
        when(flightFareRepository.countOverlappingFares(any(), any(), any(), any(), any())).thenReturn(3L);

        FlightFareRequest req = new FlightFareRequest(
                55L, 2L,
                new BigDecimal("1000000"),
                new BigDecimal("200000"),
                "VND",
                LocalDateTime.of(2026, 11, 1, 0, 0),
                LocalDateTime.of(2026, 12, 1, 0, 0));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chồng lấn")
                .hasMessageContaining("3 dòng giá");
    }

    @Test
    @DisplayName("create: ném BusinessException (1006) khi effective_to đứng trước effective_from")
    void create_effectiveToTruocEffectiveFrom_nem1006() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_SAVER", SeatClass.ECONOMY, 1L, "VN");

        when(flightRepository.findById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));

        FlightFareRequest req = new FlightFareRequest(
                55L, 2L,
                new BigDecimal("1000000"),
                new BigDecimal("200000"),
                "VND",
                LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTime.of(2026, 11, 1, 0, 0));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("effective_to");
    }

    @Test
    @DisplayName("create: chặn gắn hạng vé của hãng khác với hãng khai thác chuyến bay (1006)")
    void create_hangVeKhacHangChuyenBay_nem1006() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass vjFare = fareClass(9L, "VJ_ECON_SAVER", SeatClass.ECONOMY, 2L, "VJ");

        when(flightRepository.findById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(9L)).thenReturn(Optional.of(vjFare));

        FlightFareRequest req = new FlightFareRequest(
                55L, 9L,
                new BigDecimal("800000"),
                new BigDecimal("150000"),
                "VND",
                LocalDateTime.of(2026, 11, 1, 0, 0),
                null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("không thuộc hãng");
    }

    @Test
    @DisplayName("getPricedFares: trả về giá 3 đối tượng kèm số ghế trống và chính sách hoàn vé")
    void getPricedFares_chuyenBayHopLe_traGiaKemGheTrongVaChinhSachHoan() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_FLEX", SeatClass.ECONOMY, 1L, "VN");
        FlightFare ff = new FlightFare();
        ff.setId(101L);
        ff.setFlight(flight);
        ff.setFareClass(fc);
        ff.setBaseFare(new BigDecimal("1000000"));
        ff.setTaxFee(new BigDecimal("200000"));
        ff.setCurrency("VND");

        FareRule rule = new FareRule();
        rule.setId(5L);
        rule.setFareClass(fc);
        rule.setVersion(1);
        rule.setIsRefundable(true);
        rule.setRefundMinHoursBeforeDeparture(24);
        rule.setRefundPercent(new BigDecimal("90"));
        rule.setDescription("Hoàn 90% trước 24h");

        FlightSeatRepository.FlightCabinAvailability avail = new FlightSeatRepository.FlightCabinAvailability() {
            @Override
            public Long getFlightId() {
                return 55L;
            }

            @Override
            public SeatClass getSeatClass() {
                return SeatClass.ECONOMY;
            }

            @Override
            public Long getAvailableCount() {
                return 18L;
            }
        };

        when(flightFareRepository.findActiveFaresByFlightIds(any(), any())).thenReturn(List.of(ff));
        when(flightSeatRepository.countAvailableSeatsByFlightIdsAndCabin(any())).thenReturn(List.of(avail));
        when(fareRuleRepository.findActiveRulesByFareClassIds(any(), any())).thenReturn(List.of(rule));

        List<PricedFareResponse> res = service.getPricedFares(55L);

        assertThat(res).hasSize(1);
        PricedFareResponse item = res.get(0);
        assertThat(item.adultPrice()).isEqualByComparingTo("1200000.00");
        assertThat(item.childPrice()).isEqualByComparingTo("900000.00");
        assertThat(item.infantPrice()).isEqualByComparingTo("120000.00");
        assertThat(item.seatsAvailable()).isEqualTo(18L);
        assertThat(item.isRefundable()).isTrue();
        assertThat(item.refundPercent()).isEqualByComparingTo("90");
    }

    @Test
    @DisplayName("update: cập nhật giá 3 đối tượng và làm tròn HALF_UP chính xác")
    void update_thayDoiGiaVe_capNhatGiaBaDoiTuongVaLamTronHalfUp() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_FLEX", SeatClass.ECONOMY, 1L, "VN");
        FlightFare existing = new FlightFare();
        existing.setId(100L);
        existing.setFlight(flight);
        existing.setFareClass(fc);
        existing.setBaseFare(new BigDecimal("1000000"));
        existing.setTaxFee(new BigDecimal("200000"));
        existing.setEffectiveFrom(LocalDateTime.of(2026, 11, 1, 0, 0));

        when(flightFareRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(flightFareRepository.existsOverlappingFare(any(), any(), any(), any(), any())).thenReturn(false);
        when(flightFareRepository.save(any(FlightFare.class))).thenAnswer(inv -> inv.getArgument(0));

        FlightFareResponse updated = service.update(100L, new FlightFareRequest(
                55L, 2L,
                new BigDecimal("1500000"),
                new BigDecimal("250005"),
                "VND",
                LocalDateTime.of(2026, 11, 1, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59)));

        // Adult = 1.750.005; Child = 75% = 1.312.503.75 -> 1.312.504; Infant = 10% = 175.000.5 -> 175.001
        assertThat(updated.adultPrice()).isEqualByComparingTo("1750005.00");
        assertThat(updated.childPrice()).isEqualByComparingTo("1312504.00");
        assertThat(updated.infantPrice()).isEqualByComparingTo("175001.00");
    }

    @Test
    @DisplayName("update: chặn cập nhật khi khoảng thời gian hiệu lực mới chồng lấn dòng giá khác (1006)")
    void update_chongKhoangHieuLuc_nem1006() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_FLEX", SeatClass.ECONOMY, 1L, "VN");
        FlightFare existing = new FlightFare();
        existing.setId(100L);
        existing.setFlight(flight);
        existing.setFareClass(fc);
        existing.setEffectiveFrom(LocalDateTime.of(2026, 11, 1, 0, 0));

        when(flightFareRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(flightFareRepository.existsOverlappingFare(any(), any(), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.update(100L, new FlightFareRequest(
                55L, 2L,
                new BigDecimal("1200000"),
                new BigDecimal("200000"),
                "VND",
                LocalDateTime.of(2026, 11, 15, 0, 0),
                LocalDateTime.of(2026, 12, 15, 0, 0))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chồng lấn");
    }

    @Test
    @DisplayName("list: báo lỗi khi ngày lọc validTo nhỏ hơn validFrom")
    void list_validToTruocValidFrom_nemBusinessException() {
        var query = new com.example.domesticflightbookingwebbackend.common.ListQuery();
        assertThatThrownBy(() -> service.list(
                query, null, null,
                java.time.LocalDate.of(2026, 12, 15),
                java.time.LocalDate.of(2026, 12, 1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ngày kết thúc");
    }

    @Test
    @DisplayName("listOverlaps: trả về danh sách phân trang các dòng giá vé bị chồng lấn hiệu lực")
    void listOverlaps_coDuLieuTrung_traDanhSachPhanTrang() {
        Flight flight = flight(55L, "VN165", 1L, "VN");
        FareClass fc = fareClass(2L, "VN_ECON_SAVER", SeatClass.ECONOMY, 1L, "VN");
        FlightFare f1 = new FlightFare();
        f1.setId(201L);
        f1.setFlight(flight);
        f1.setFareClass(fc);
        f1.setBaseFare(new BigDecimal("1000000"));
        f1.setTaxFee(new BigDecimal("160000"));
        f1.setCurrency("VND");
        f1.setEffectiveFrom(LocalDateTime.of(2026, 12, 1, 0, 0));
        f1.setEffectiveTo(LocalDateTime.of(2026, 12, 10, 0, 0));

        when(flightFareRepository.findOverlappingFares(any(), any(), any(), any(), any(), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(f1)));

        var query = new com.example.domesticflightbookingwebbackend.common.ListQuery();
        query.setPage(1);
        query.setSize(10);
        var page = service.listOverlaps(
                55L, 2L,
                LocalDateTime.of(2026, 12, 5, 0, 0),
                LocalDateTime.of(2026, 12, 15, 0, 0),
                null,
                query);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).id()).isEqualTo(201L);
        assertThat(page.pagination().totalItems()).isEqualTo(1L);
    }

    private Flight flight(Long id, String number, Long airlineId, String airlineCode) {
        Airline airline = new Airline();
        airline.setId(airlineId);
        airline.setAirlineCode(airlineCode);
        airline.setAirlineName(airlineCode);
        airline.setIsDeleted(false);

        Flight f = new Flight();
        f.setId(id);
        f.setFlightNumber(number);
        f.setAirline(airline);
        f.setIsDeleted(false);
        return f;
    }

    private FareClass fareClass(Long id, String code, SeatClass seatClass, Long airlineId, String airlineCode) {
        Airline airline = new Airline();
        airline.setId(airlineId);
        airline.setAirlineCode(airlineCode);
        airline.setAirlineName(airlineCode);
        airline.setIsDeleted(false);

        FareClass fc = new FareClass();
        fc.setId(id);
        fc.setAirline(airline);
        fc.setFareClassCode(code);
        fc.setFareClassName(code);
        fc.setSeatClass(seatClass);
        fc.setIsActive(true);
        fc.setIsDeleted(false);
        return fc;
    }
}
