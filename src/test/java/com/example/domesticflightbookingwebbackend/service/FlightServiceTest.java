package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.dto.request.flight.FlightRequest;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightSearchResult;
import com.example.domesticflightbookingwebbackend.dto.response.flight.PricedFareResponse;
import com.example.domesticflightbookingwebbackend.entity.Aircraft;
import com.example.domesticflightbookingwebbackend.entity.Airline;
import com.example.domesticflightbookingwebbackend.entity.Airport;
import com.example.domesticflightbookingwebbackend.entity.City;
import com.example.domesticflightbookingwebbackend.entity.Flight;
import com.example.domesticflightbookingwebbackend.entity.FlightOperationStatus;
import com.example.domesticflightbookingwebbackend.entity.FlightSeatStatus;
import com.example.domesticflightbookingwebbackend.entity.SalesStatus;
import com.example.domesticflightbookingwebbackend.entity.TripType;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.mapper.AircraftMapper;
import com.example.domesticflightbookingwebbackend.mapper.AirlineMapper;
import com.example.domesticflightbookingwebbackend.mapper.AirportMapper;
import com.example.domesticflightbookingwebbackend.mapper.CityMapper;
import com.example.domesticflightbookingwebbackend.mapper.FlightMapper;
import com.example.domesticflightbookingwebbackend.repository.AircraftRepository;
import com.example.domesticflightbookingwebbackend.repository.AircraftSeatRepository;
import com.example.domesticflightbookingwebbackend.repository.AirlineRepository;
import com.example.domesticflightbookingwebbackend.repository.AirportRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingSegmentRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightFareRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightSeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("FlightService — Vòng đời chuyến bay, chuyến bổ sung, tìm kiếm và tránh N+1")
class FlightServiceTest {

    private FlightRepository flightRepository;
    private AirlineRepository airlineRepository;
    private AircraftRepository aircraftRepository;
    private AirportRepository airportRepository;
    private AircraftSeatRepository aircraftSeatRepository;
    private FlightFareRepository flightFareRepository;
    private FlightSeatRepository flightSeatRepository;
    private BookingSegmentRepository bookingSegmentRepository;
    private FlightFareService flightFareService;
    private SeatInventoryService seatInventoryService;
    private NotificationService notificationService;
    private FlightService service;

    @BeforeEach
    void setUp() {
        flightRepository = mock(FlightRepository.class);
        airlineRepository = mock(AirlineRepository.class);
        aircraftRepository = mock(AircraftRepository.class);
        airportRepository = mock(AirportRepository.class);
        aircraftSeatRepository = mock(AircraftSeatRepository.class);
        flightFareRepository = mock(FlightFareRepository.class);
        flightSeatRepository = mock(FlightSeatRepository.class);
        bookingSegmentRepository = mock(BookingSegmentRepository.class);
        flightFareService = mock(FlightFareService.class);
        seatInventoryService = mock(SeatInventoryService.class);
        notificationService = mock(NotificationService.class);

        FlightMapper flightMapper = new FlightMapper(
                new AirlineMapper(),
                new AircraftMapper(),
                new AirportMapper(new CityMapper()));

        service = new FlightService(
                flightRepository,
                airlineRepository,
                aircraftRepository,
                airportRepository,
                aircraftSeatRepository,
                flightFareRepository,
                flightSeatRepository,
                bookingSegmentRepository,
                flightFareService,
                seatInventoryService,
                flightMapper,
                new RouteDurationEstimator());
        service.setNotificationService(notificationService);
    }

    @Test
    @DisplayName("create: tạo chuyến bay hợp lệ khởi tạo trạng thái DRAFT và CLOSED")
    void create_duLieuHopLe_khoiTaoDraftVaClosed() {
        Airline vn = airline(1L, "VN");
        Aircraft aircraft = aircraft(3L, "VN-A321-05", 180);
        Airport han = airport(1L, "HAN");
        Airport dad = airport(3L, "DAD");

        when(airlineRepository.findById(1L)).thenReturn(Optional.of(vn));
        when(aircraftRepository.findById(3L)).thenReturn(Optional.of(aircraft));
        when(aircraftSeatRepository.countByAircraftId(3L)).thenReturn(180L);
        when(airportRepository.findById(1L)).thenReturn(Optional.of(han));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(dad));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(any(), any()))
                .thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> {
            Flight f = inv.getArgument(0);
            f.setId(55L);
            return f;
        });

        FlightResponse res = service.create(new FlightRequest(
                "vn165", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                null, null, null, null));

        assertThat(res.id()).isEqualTo(55L);
        assertThat(res.flightNumber()).isEqualTo("VN165");
        assertThat(res.durationMinutes()).isEqualTo(85L);
        assertThat(res.operationStatus()).isEqualTo("DRAFT");
        assertThat(res.salesStatus()).isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("create: tự sinh số hiệu chuyến bay theo quy ước hàng năm khi để trống")
    void create_boTrongSoHieu_tuSinhTheoQuyUocHangNam() {
        Airline airline = airline(1L, "9G");
        Aircraft aircraft = aircraft(3L, "9G-A320-01", 180);
        Airport han = airport(1L, "HAN");
        Airport dad = airport(3L, "DAD");

        when(airlineRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(airline));
        when(aircraftRepository.findById(3L)).thenReturn(Optional.of(aircraft));
        when(aircraftSeatRepository.countByAircraftId(3L)).thenReturn(180L);
        when(airportRepository.findById(1L)).thenReturn(Optional.of(han));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(dad));
        when(flightRepository.findFlightNumbersForSchedule(
                any(), any(), any(), anyInt(), anyInt())).thenReturn(List.of());
        when(flightRepository.findAllFlightNumbers(any())).thenReturn(List.of("9G400_20260601"));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(any(), any()))
                .thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> {
            Flight f = inv.getArgument(0);
            f.setId(56L);
            return f;
        });

        FlightResponse res = service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 7, 1, 8, 0),
                LocalDateTime.of(2026, 7, 1, 9, 25),
                null, null, null, null));

        assertThat(res.flightNumber()).isEqualTo("9G401_20260701");
        verify(airlineRepository).findByIdForUpdate(1L);
    }

    @Test
    @DisplayName("create: tái sử dụng đúng số hiệu của chuyến cùng tuyến, cùng khung giờ")
    void create_cungTuyenCungGio_taiDungDungSoHieu() {
        Airline airline = airline(1L, "9G");
        Aircraft aircraft = aircraft(3L, "9G-A320-01", 180);
        Airport han = airport(1L, "HAN");
        Airport dad = airport(3L, "DAD");

        when(airlineRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(airline));
        when(aircraftRepository.findById(3L)).thenReturn(Optional.of(aircraft));
        when(aircraftSeatRepository.countByAircraftId(3L)).thenReturn(180L);
        when(airportRepository.findById(1L)).thenReturn(Optional.of(han));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(dad));
        when(flightRepository.findFlightNumbersForSchedule(
                any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of("9G77_20260601"));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(any(), any()))
                .thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> {
            Flight f = inv.getArgument(0);
            f.setId(57L);
            return f;
        });

        FlightResponse res = service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 7, 1, 8, 0),
                LocalDateTime.of(2026, 7, 1, 9, 25),
                null, null, null, null));

        assertThat(res.flightNumber()).isEqualTo("9G77_20260701");
    }

    @Test
    @DisplayName("create: chặn tạo chuyến bay khi sân bay đi trùng sân bay đến (1006)")
    void create_sanBayDiTrungSanBayDen_nem1006() {
        FlightRequest req = new FlightRequest(
                "VN165", 1L, 3L, 1L, 1L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                null, null, null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("trùng nhau");
    }

    @Test
    @DisplayName("create: từ chối gán máy bay chưa đủ sơ đồ ghế theo sức chứa (1006)")
    void create_mayBayChuaDuSoDoGhe_nem1006() {
        Airline vn = airline(1L, "VN");
        Aircraft aircraft = aircraft(3L, "VN-A321-05", 180);

        when(airlineRepository.findById(1L)).thenReturn(Optional.of(vn));
        when(aircraftRepository.findById(3L)).thenReturn(Optional.of(aircraft));
        when(aircraftSeatRepository.countByAircraftId(3L)).thenReturn(120L);

        FlightRequest req = new FlightRequest(
                "VN165", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                null, null, null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chưa có sơ đồ ghế đủ sức chứa");
    }

    @Test
    @DisplayName("create: ném DuplicateResourceException (1005) khi trùng số hiệu và giờ khởi hành")
    void create_trungSoHieuVaGioKhoiHanh_nem1005() {
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(any(), any()))
                .thenReturn(true);

        FlightRequest req = new FlightRequest(
                "VN165", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                null, null, null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("activate: kích hoạt mở bán tự động sinh tồn ghế và chuyển OPEN / SCHEDULED")
    void activate_daCoGiaVe_sinhTonGheVaChuyenOpenScheduled() {
        Flight flight = existingFlight(55L, "VN165");
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightFareRepository.existsByFlightId(55L)).thenReturn(true);
        when(flightSeatRepository.existsByFlightId(55L)).thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        FlightResponse res = service.activate(55L);

        verify(seatInventoryService).generateInventory(55L);
        assertThat(res.salesStatus()).isEqualTo("OPEN");
        assertThat(res.operationStatus()).isEqualTo("SCHEDULED");
    }

    @Test
    @DisplayName("activate: chặn mở bán chuyến bay khi chưa cấu hình giá vé (1006)")
    void activate_chuaCoGiaVe_nem1006() {
        Flight flight = existingFlight(55L, "VN165");
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightFareRepository.existsByFlightId(55L)).thenReturn(false);

        assertThatThrownBy(() -> service.activate(55L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chưa được cấu hình giá vé");
    }

    @Test
    @DisplayName("update: không cho phép đổi máy bay khi chuyến đã có hành khách đặt chỗ (1006)")
    void update_doiMayBayKhiDaCoBooking_nem1006() {
        Flight flight = existingFlight(55L, "VN165");
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(bookingSegmentRepository.existsByFlightId(55L)).thenReturn(true);

        FlightRequest req = new FlightRequest(
                "VN165", 1L, 99L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                "SCHEDULED", "OPEN", null, null);

        assertThatThrownBy(() -> service.update(55L, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("đổi máy bay");
    }

    @Test
    @DisplayName("update: bắt buộc nhập lý do khi chuyển trạng thái chậm chuyến DELAYED")
    void update_chamChuyenThieuLyDo_nemBusinessException() {
        Flight flight = existingFlight(55L, "9G77_20261125");
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));

        FlightRequest req = new FlightRequest(
                "9G77_20261125", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 30),
                LocalDateTime.of(2026, 11, 25, 7, 55),
                "DELAYED", "OPEN", null, "   ");

        assertThatThrownBy(() -> service.update(55L, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("lý do");
    }

    @Test
    @DisplayName("update: chậm chuyến có lý do sẽ lưu statusReason và gửi thông báo cho khách cùng nhân viên")
    void update_chamChuyenCoLyDo_luuLyDoVaGuiThongBaoDungLinkVaLyDo() {
        Flight flight = existingFlight(55L, "9G77_20261125");
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        flight.setSalesStatus(SalesStatus.OPEN);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        var customer = new com.example.domesticflightbookingwebbackend.entity.User();
        customer.setId(88L);
        var booking = new com.example.domesticflightbookingwebbackend.entity.Booking();
        booking.setId(1049L);
        booking.setUser(customer);
        booking.setStatus(com.example.domesticflightbookingwebbackend.entity.BookingStatus.PENDING_PAYMENT);
        var seg = new com.example.domesticflightbookingwebbackend.entity.BookingSegment();
        seg.setBooking(booking);
        seg.setFlight(flight);
        when(bookingSegmentRepository.findByFlightId(55L)).thenReturn(List.of(seg));

        FlightResponse res = service.update(55L, new FlightRequest(
                "9G77_20261125", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                "DELAYED", "OPEN", null, "Thời tiết xấu tại sân bay Nội Bài"));

        assertThat(res.operationStatus()).isEqualTo("DELAYED");
        assertThat(res.statusReason()).isEqualTo("Thời tiết xấu tại sân bay Nội Bài");
        verify(notificationService).notifyStaffAndAdmins(
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_DELAYED),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.contains("Thời tiết xấu tại sân bay Nội Bài"),
                org.mockito.ArgumentMatchers.eq("/admin/flights/55"),
                org.mockito.ArgumentMatchers.anyString());
        verify(notificationService).notify(
                org.mockito.ArgumentMatchers.eq(88L),
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_DELAYED),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.contains("Thời tiết xấu tại sân bay Nội Bài"),
                org.mockito.ArgumentMatchers.eq("/account/bookings/1049"),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("update: hủy chuyến có lý do sẽ tự động đóng bán và thông báo kèm lý do")
    void update_huyChuyenCoLyDo_dongBanVaGuiThongBaoKemLyDo() {
        Flight flight = existingFlight(55L, "9G77_20261125");
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        flight.setSalesStatus(SalesStatus.OPEN);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingSegmentRepository.findByFlightId(55L)).thenReturn(List.of());

        FlightResponse res = service.update(55L, new FlightRequest(
                "9G77_20261125", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 11, 25, 6, 0),
                LocalDateTime.of(2026, 11, 25, 7, 25),
                "CANCELLED", "OPEN", null, "Điều chỉnh lịch khai thác tàu bay"));

        assertThat(res.operationStatus()).isEqualTo("CANCELLED");
        assertThat(res.salesStatus()).isEqualTo("CLOSED");
        assertThat(res.statusReason()).isEqualTo("Điều chỉnh lịch khai thác tàu bay");
        verify(notificationService).notifyStaffAndAdmins(
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_CANCELLED),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.contains("Điều chỉnh lịch khai thác tàu bay"),
                org.mockito.ArgumentMatchers.eq("/admin/flights/55"),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("update: đổi ngày khởi hành tự động cập nhật hậu tố ngày trên số hiệu chuyến")
    void update_doiNgayKhoiHanh_tuCapNhatHauToNgaySoHieu() {
        Flight flight = existingFlight(55L, "9G77_20260701");
        flight.setOperationStatus(FlightOperationStatus.DRAFT);
        flight.setSalesStatus(SalesStatus.CLOSED);
        flight.setScheduledDeparture(LocalDateTime.of(2026, 7, 1, 8, 0));
        flight.setScheduledArrival(LocalDateTime.of(2026, 7, 1, 9, 25));
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        FlightResponse res = service.update(55L, new FlightRequest(
                "9G77_20260701", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 8, 15, 8, 0),
                LocalDateTime.of(2026, 8, 15, 9, 25),
                "DRAFT", "CLOSED", null, null));

        assertThat(res.flightNumber()).isEqualTo("9G77_20260815");
    }

    @Test
    @DisplayName("update: chặn chỉnh giờ bay khi chuyến đang mở bán hoặc đã có khách đặt chỗ")
    void update_dangMoBanHoacDaCoKhach_chanChinhGioBay() {
        Flight openFlight = existingFlight(55L, "VN165_20261205");
        openFlight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        openFlight.setSalesStatus(SalesStatus.OPEN);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(openFlight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);

        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L,
                openFlight.getScheduledDeparture().plusMinutes(30),
                openFlight.getScheduledArrival().plusMinutes(30),
                "SCHEDULED", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("đang mở bán");

        // Đã đóng bán nhưng đã có khách đặt chỗ cũng chặn chỉnh giờ bay
        openFlight.setSalesStatus(SalesStatus.CLOSED);
        when(bookingSegmentRepository.existsByFlightId(55L)).thenReturn(true);
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L,
                openFlight.getScheduledDeparture().plusMinutes(30),
                openFlight.getScheduledArrival().plusMinutes(30),
                "SCHEDULED", "CLOSED", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("đặt chỗ");
    }

    @Test
    @DisplayName("update: chuyển sang BOARDING gửi thông báo Đang lên tàu tới khách và nhân viên")
    void update_chuyenTrangThaiBoarding_guiThongBaoChoKhachVaStaff() {
        Flight flight = existingFlight(55L, "9G77_20261125");
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        flight.setSalesStatus(SalesStatus.OPEN);
        LocalDateTime nearDep = LocalDateTime.now().plusHours(1);
        LocalDateTime nearArr = nearDep.plusMinutes(85);
        flight.setScheduledDeparture(nearDep);
        flight.setScheduledArrival(nearArr);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        var customer = new com.example.domesticflightbookingwebbackend.entity.User();
        customer.setId(88L);
        var activeBooking = new com.example.domesticflightbookingwebbackend.entity.Booking();
        activeBooking.setId(1049L);
        activeBooking.setUser(customer);
        activeBooking.setStatus(com.example.domesticflightbookingwebbackend.entity.BookingStatus.CONFIRMED);
        var seg = new com.example.domesticflightbookingwebbackend.entity.BookingSegment();
        seg.setBooking(activeBooking);
        seg.setFlight(flight);

        when(bookingSegmentRepository.findByFlightId(55L)).thenReturn(List.of(seg));

        FlightResponse res = service.update(55L, new FlightRequest(
                "9G77_20261125", 1L, 3L, 1L, 3L,
                nearDep,
                nearArr,
                "BOARDING", "OPEN", null, null));

        assertThat(res.operationStatus()).isEqualTo("BOARDING");
        verify(notificationService).notifyStaffAndAdmins(
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_SCHEDULE_CHANGED),
                org.mockito.ArgumentMatchers.contains("Đang lên tàu"),
                org.mockito.ArgumentMatchers.contains("Đang lên tàu"),
                org.mockito.ArgumentMatchers.eq("/admin/flights/55"),
                org.mockito.ArgumentMatchers.anyString());
        verify(notificationService).notify(
                org.mockito.ArgumentMatchers.eq(88L),
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_SCHEDULE_CHANGED),
                org.mockito.ArgumentMatchers.contains("Đang lên tàu"),
                org.mockito.ArgumentMatchers.contains("Đang lên tàu"),
                org.mockito.ArgumentMatchers.eq("/account/bookings/1049"),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("update: chặn chuyển trạng thái nhảy cóc vòng đời hoặc kích hoạt quá sớm trước giờ bay")
    void update_saiVongDoiHoacChuaDenGio_nemBusinessException() {
        Flight scheduledFuture = existingFlight(55L, "9G77_20261225");
        scheduledFuture.setOperationStatus(FlightOperationStatus.SCHEDULED);
        scheduledFuture.setSalesStatus(SalesStatus.OPEN);
        LocalDateTime futureDep = LocalDateTime.now().plusDays(5);
        LocalDateTime futureArr = futureDep.plusMinutes(90);
        scheduledFuture.setScheduledDeparture(futureDep);
        scheduledFuture.setScheduledArrival(futureArr);

        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(scheduledFuture));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(scheduledFuture.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(scheduledFuture.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(scheduledFuture.getArrivalAirport()));

        // Nhảy cóc SCHEDULED -> ARRIVED bị chặn
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "9G77_20261225", 1L, 3L, 1L, 3L, futureDep, futureArr,
                "ARRIVED", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Không thể chuyển trạng thái");

        // BOARDING quá sớm (> 3h trước giờ bay) bị chặn
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "9G77_20261225", 1L, 3L, 1L, 3L, futureDep, futureArr,
                "BOARDING", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("3 giờ");

        // DEPARTED quá sớm khi đang BOARDING bị chặn
        scheduledFuture.setOperationStatus(FlightOperationStatus.BOARDING);
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "9G77_20261225", 1L, 3L, 1L, 3L, futureDep, futureArr,
                "DEPARTED", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("30 phút");

        // ARRIVED trước giờ khởi hành khi đang DEPARTED bị chặn
        scheduledFuture.setOperationStatus(FlightOperationStatus.DEPARTED);
        scheduledFuture.setScheduledDeparture(futureDep);
        scheduledFuture.setScheduledArrival(futureArr);
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "9G77_20261225", 1L, 3L, 1L, 3L, futureDep, futureArr,
                "ARRIVED", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chưa đến giờ khởi hành");
    }

    @Test
    @DisplayName("create: từ chối tạo mới nếu truyền trạng thái vận hành khác DRAFT")
    void create_trangThaiKhacDraft_nemBusinessException() {
        FlightRequest req = new FlightRequest(
                "VN165", 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 5, 8, 0),
                LocalDateTime.of(2026, 12, 5, 9, 25),
                "SCHEDULED", "OPEN", null, null);

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("DRAFT");
    }

    @Test
    @DisplayName("create: tạo chuyến bay bổ sung cùng giờ chuyến gốc sẽ sinh số hiệu mới độc lập")
    void create_chuyenBoSungCungGioChuyenGoc_sinhSoHieuMoiKhacChuyenGoc() {
        Airline airline = airline(1L, "9G");
        Aircraft aircraft = aircraft(3L, "9G-A320-02", 180);
        Airport han = airport(1L, "HAN");
        Airport dad = airport(3L, "DAD");

        Flight parent = existingFlight(10L, "9G77_20261205");
        parent.setAirline(airline);
        parent.setDepartureAirport(han);
        parent.setArrivalAirport(dad);
        parent.setOperationStatus(FlightOperationStatus.SCHEDULED);
        parent.setSalesStatus(SalesStatus.OPEN);
        LocalDateTime depTime = LocalDateTime.of(2026, 12, 5, 8, 0);
        LocalDateTime arrTime = LocalDateTime.of(2026, 12, 5, 9, 25);
        parent.setScheduledDeparture(depTime);
        parent.setScheduledArrival(arrTime);

        when(flightRepository.findWithDetailsById(10L)).thenReturn(Optional.of(parent));
        FlightSeatRepository.FlightSeatSummary fullSummary = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(fullSummary.getFlightId()).thenReturn(10L);
        when(fullSummary.getTotalSeats()).thenReturn(180L);
        when(fullSummary.getAvailableSeats()).thenReturn(5L); // 97.2% >= 95%
        when(flightSeatRepository.summarizeSeatsByFlightIds(List.of(10L))).thenReturn(List.of(fullSummary));
        when(airlineRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(airline));
        when(aircraftRepository.findById(3L)).thenReturn(Optional.of(aircraft));
        when(aircraftSeatRepository.countByAircraftId(3L)).thenReturn(180L);
        when(airportRepository.findById(1L)).thenReturn(Optional.of(han));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(dad));
        when(flightRepository.findAllFlightNumbers(1L)).thenReturn(List.of("9G77_20261205", "9G400_20261201"));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(any(), any()))
                .thenReturn(false);
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> {
            Flight f = inv.getArgument(0);
            f.setId(99L);
            return f;
        });

        FlightResponse res = service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L, depTime, arrTime, null, null, 10L, null));

        assertThat(res.id()).isEqualTo(99L);
        assertThat(res.flightNumber()).isEqualTo("9G401_20261205");
        assertThat(res.flightNumber()).isNotEqualTo(parent.getFlightNumber());
        assertThat(res.parentFlightId()).isEqualTo(10L);
        assertThat(res.operationStatus()).isEqualTo("DRAFT");
        assertThat(res.salesStatus()).isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("create: chuyến bay bổ sung phải cùng ngày, cùng tuyến và không lồng quá cấp 1")
    void create_chuyenBoSungSaiNgayTuyenHoacLongCap_nemBusinessException() {
        Flight parent = existingFlight(10L, "VN165_20261205");
        parent.setOperationStatus(FlightOperationStatus.SCHEDULED);
        parent.setSalesStatus(SalesStatus.OPEN);
        parent.setScheduledDeparture(LocalDateTime.of(2026, 12, 5, 8, 0));
        parent.setScheduledArrival(LocalDateTime.of(2026, 12, 5, 9, 25));

        when(flightRepository.findWithDetailsById(10L)).thenReturn(Optional.of(parent));
        FlightSeatRepository.FlightSeatSummary fullSummary = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(fullSummary.getFlightId()).thenReturn(10L);
        when(fullSummary.getTotalSeats()).thenReturn(200L);
        when(fullSummary.getAvailableSeats()).thenReturn(10L); // đúng 95%
        when(flightSeatRepository.summarizeSeatsByFlightIds(List.of(10L))).thenReturn(List.of(fullSummary));

        // Khác ngày khởi hành
        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 6, 8, 0),
                LocalDateTime.of(2026, 12, 6, 9, 25),
                null, null, 10L, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cùng ngày");

        // Khác tuyến bay
        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 2L,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 11, 25),
                null, null, 10L, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cùng chặng bay");

        // Chuyến gốc đã là chuyến bổ sung (lồng nhiều cấp)
        Flight grandParent = existingFlight(1L, "VN100_20261205");
        parent.setParentFlight(grandParent);
        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 11, 25),
                null, null, 10L, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cấp 1");
    }

    @Test
    @DisplayName("create: chặn chuyến bay nội địa có giờ đến qua ngày hoặc vượt quá 240 phút")
    void create_gioDenQuaNgayHoacQua240Phut_nemBusinessException() {
        // Ngày đến sau ngày khởi hành (bay qua ngày)
        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 1, 22, 30),
                LocalDateTime.of(2026, 12, 2, 0, 15),
                null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("trùng ngày khởi hành");

        // Thời gian bay quá 4 giờ (241 phút) trong cùng ngày
        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                LocalDateTime.of(2026, 12, 1, 12, 1),
                null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("240 phút");
    }

    @Test
    @DisplayName("update: chuyến chưa mở bán chỉ cho phép chuyển sang CANCELLED, chặn DELAYED")
    void update_chuyenChuaMoBan_chiChoPhepHuyChuyen() {
        Flight closedFlight = existingFlight(55L, "VN165_20261205");
        closedFlight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        closedFlight.setSalesStatus(SalesStatus.CLOSED);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(closedFlight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(closedFlight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(closedFlight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(closedFlight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingSegmentRepository.findByFlightId(55L)).thenReturn(List.of());

        // Đổi sang DELAYED khi chưa mở bán bị chặn
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L,
                closedFlight.getScheduledDeparture(), closedFlight.getScheduledArrival(),
                "DELAYED", "CLOSED", null, "Thời tiết xấu")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chưa mở bán");

        // Hủy chuyến (CANCELLED) khi chưa mở bán vẫn được phép
        FlightResponse cancelled = service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L,
                closedFlight.getScheduledDeparture(), closedFlight.getScheduledArrival(),
                "CANCELLED", "CLOSED", null, "Hủy trước khi mở bán"));
        assertThat(cancelled.operationStatus()).isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("create: từ chối mở chuyến bổ sung khi chuyến gốc chưa mở bán hoặc lấp đầy dưới 95%")
    void create_chuyenGocChuaMoBanHoacDuoi95PhanTram_nemBusinessException() {
        Flight parent = existingFlight(10L, "VN165_20261205");
        parent.setOperationStatus(FlightOperationStatus.SCHEDULED);
        parent.setSalesStatus(SalesStatus.CLOSED);
        parent.setScheduledDeparture(LocalDateTime.of(2026, 12, 5, 8, 0));
        parent.setScheduledArrival(LocalDateTime.of(2026, 12, 5, 9, 25));
        when(flightRepository.findWithDetailsById(10L)).thenReturn(Optional.of(parent));

        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 11, 25),
                null, null, 10L, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("chưa mở bán");

        // Mở bán nhưng mới lấp đầy 94% (188/200) -> bị chặn
        parent.setSalesStatus(SalesStatus.OPEN);
        FlightSeatRepository.FlightSeatSummary under95 = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(under95.getFlightId()).thenReturn(10L);
        when(under95.getTotalSeats()).thenReturn(200L);
        when(under95.getAvailableSeats()).thenReturn(12L);
        when(flightSeatRepository.summarizeSeatsByFlightIds(List.of(10L))).thenReturn(List.of(under95));

        assertThatThrownBy(() -> service.create(new FlightRequest(
                null, 1L, 3L, 1L, 3L,
                LocalDateTime.of(2026, 12, 5, 10, 0),
                LocalDateTime.of(2026, 12, 5, 11, 25),
                null, null, 10L, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("95%");
    }

    @Test
    @DisplayName("getRouteDuration: ước lượng thời gian bay dự kiến và ngưỡng cảnh báo theo chặng")
    void getRouteDuration_capSanBayHopLe_tinhThoiGianBayDuKien() {
        when(airportRepository.findById(1L)).thenReturn(Optional.of(airport(1L, "HAN")));
        when(airportRepository.findById(2L)).thenReturn(Optional.of(airport(2L, "SGN")));

        var res = service.getRouteDuration(1L, 2L);
        assertThat(res.expectedMinutes()).isBetween(110, 145);
        assertThat(res.warnMinutes()).isGreaterThan(res.expectedMinutes());
        assertThat(res.maxMinutes()).isEqualTo(240L);
    }

    @Test
    @DisplayName("update: tự động đóng bán (CLOSED) khi chuyến chuyển sang DEPARTED hoặc ARRIVED")
    void update_chuyenDepartedHoacArrived_tuDongDongBan() {
        Flight flight = existingFlight(55L, "VN165_20261205");
        flight.setOperationStatus(FlightOperationStatus.BOARDING);
        flight.setSalesStatus(SalesStatus.OPEN);
        LocalDateTime nearDep = LocalDateTime.now().plusMinutes(10);
        LocalDateTime nearArr = nearDep.plusMinutes(85);
        flight.setScheduledDeparture(nearDep);
        flight.setScheduledArrival(nearArr);

        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(flight.getAirline()));
        when(airportRepository.findById(1L)).thenReturn(Optional.of(flight.getDepartureAirport()));
        when(airportRepository.findById(3L)).thenReturn(Optional.of(flight.getArrivalAirport()));
        when(flightRepository.save(any(Flight.class))).thenAnswer(inv -> inv.getArgument(0));

        FlightResponse res = service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L, nearDep, nearArr, "DEPARTED", "OPEN", null, null));

        assertThat(res.operationStatus()).isEqualTo("DEPARTED");
        assertThat(res.salesStatus()).isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("update: chặn đổi tuyến bay khi đã có booking và chặn sửa chuyến đã ARRIVED")
    void update_doiTuyenCoBookingHoacChuyenKetThuc_nemBusinessException() {
        Flight flight = existingFlight(55L, "VN165_20261205");
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(any(), any(), any()))
                .thenReturn(false);
        when(bookingSegmentRepository.existsByFlightId(55L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 2L,
                flight.getScheduledDeparture(), flight.getScheduledArrival(),
                "SCHEDULED", "OPEN", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tuyến bay");

        flight.setOperationStatus(FlightOperationStatus.ARRIVED);
        assertThatThrownBy(() -> service.update(55L, new FlightRequest(
                "VN165_20261205", 1L, 3L, 1L, 3L,
                flight.getScheduledDeparture(), flight.getScheduledArrival(),
                "ARRIVED", "CLOSED", null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("kết thúc");
    }

    @Test
    @DisplayName("list: lọc bộ lọc ghế LOW_SEATS và sắp xếp theo available_seats tăng dần đúng thứ tự")
    void list_locLowSeatsVaSapXepAvailableAsc_traDungThuTu() {
        Flight f1 = existingFlight(55L, "VN165");
        Flight f2 = existingFlight(56L, "VN166");

        ListQuery query = new ListQuery();
        query.setPage(1);
        query.setSize(20);
        query.setSort("available_seats,asc");

        when(flightRepository.findFlightIdsWithSeatMetrics(
                org.mockito.ArgumentMatchers.eq(-1L),
                org.mockito.ArgumentMatchers.eq(-1L),
                org.mockito.ArgumentMatchers.eq(-1L),
                org.mockito.ArgumentMatchers.eq(false),
                any(), any(),
                org.mockito.ArgumentMatchers.eq(""),
                org.mockito.ArgumentMatchers.eq(""),
                org.mockito.ArgumentMatchers.eq(true),
                any(),
                org.mockito.ArgumentMatchers.eq(""),
                org.mockito.ArgumentMatchers.eq("%%"),
                org.mockito.ArgumentMatchers.eq("LOW_SEATS"),
                org.mockito.ArgumentMatchers.eq("AVAIL_ASC"),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(56L, 55L)));
        when(flightRepository.findWithDetailsByIdIn(List.of(56L, 55L))).thenReturn(List.of(f1, f2));

        FlightSeatRepository.FlightSeatSummary sum56 = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(sum56.getFlightId()).thenReturn(56L);
        when(sum56.getTotalSeats()).thenReturn(180L);
        when(sum56.getAvailableSeats()).thenReturn(4L);

        FlightSeatRepository.FlightSeatSummary sum55 = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(sum55.getFlightId()).thenReturn(55L);
        when(sum55.getTotalSeats()).thenReturn(180L);
        when(sum55.getAvailableSeats()).thenReturn(12L);

        when(flightSeatRepository.summarizeSeatsByFlightIds(List.of(56L, 55L)))
                .thenReturn(List.of(sum55, sum56));

        PageData<FlightResponse> page = service.list(
                query, null, null, null, null, null, null, "LOW_SEATS");

        assertThat(page.items()).extracting(FlightResponse::id).containsExactly(56L, 55L);
        assertThat(page.items().get(0).availableSeats()).isEqualTo(4);
        assertThat(page.items().get(1).availableSeats()).isEqualTo(12);
    }

    @Test
    @DisplayName("search: lọc bỏ hạng vé không đủ ghế theo số khách và trả giá thấp nhất")
    void search_locChuyenDuGhe_traVeHangVeVaGiaThapNhat() {
        Flight flight = existingFlight(55L, "VN165");
        flight.setSalesStatus(SalesStatus.OPEN);
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);

        PricedFareResponse saver = new PricedFareResponse(
                101L, 2L, "VN_ECON_SAVER", "Phổ thông tiết kiệm", "ECONOMY",
                new BigDecimal("760000"), new BigDecimal("130000"),
                new BigDecimal("890000"), new BigDecimal("667500"), new BigDecimal("89000"),
                "VND", 4L, false, 0, BigDecimal.ZERO, null);
        PricedFareResponse biz = new PricedFareResponse(
                102L, 7L, "VN_BIZ_FLEX", "Thương gia linh hoạt", "BUSINESS",
                new BigDecimal("2800000"), new BigDecimal("350000"),
                new BigDecimal("3150000"), new BigDecimal("2362500"), new BigDecimal("315000"),
                "VND", 1L, true, 24, new BigDecimal("100"), null);

        when(flightRepository.findOpenFlightsForSearch(any(), any(), any(), any()))
                .thenReturn(List.of(flight));
        when(flightFareService.getPricedFaresByFlightIds(List.of(55L)))
                .thenReturn(Map.of(55L, List.of(saver, biz)));

        List<FlightSearchResult> results = service.search(
                1L, 3L, LocalDate.now().plusDays(2), 2, TripType.ONE_WAY);

        assertThat(results).hasSize(1);
        FlightSearchResult item = results.get(0);
        // Hạng Thương gia chỉ còn 1 ghế (< 2 khách) nên bị lọc bỏ, chỉ còn Phổ thông tiết kiệm (4 ghế)
        assertThat(item.fares()).hasSize(1);
        assertThat(item.lowestAdultPrice()).isEqualByComparingTo("890000");
        assertThat(item.lowestFareClassCode()).isEqualTo("VN_ECON_SAVER");
    }

    @Test
    @DisplayName("search: từ chối tìm kiếm chuyến bay cho ngày trong quá khứ (1001)")
    void search_ngayTrongQuaKhu_nem1001() {
        LocalDate yesterday = LocalDate.now().minusDays(1);

        assertThatThrownBy(() -> service.search(1L, 3L, yesterday, 1, TripType.ONE_WAY))
                .isInstanceOf(com.example.domesticflightbookingwebbackend.exception.AppException.class)
                .hasMessageContaining("quá khứ");
    }

    @Test
    @DisplayName("search: tìm kiếm ngày hôm nay chỉ lọc chuyến khởi hành từ thời điểm hiện tại trở đi")
    void search_ngayHomNay_chiTimTuThoiDiemHienTai() {
        LocalDate today = LocalDate.now();
        when(flightRepository.findOpenFlightsForSearch(any(), any(), any(), any()))
                .thenReturn(List.of());

        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        service.search(1L, 3L, today, 1, TripType.ONE_WAY);

        org.mockito.ArgumentCaptor<LocalDateTime> startCaptor = org.mockito.ArgumentCaptor.forClass(LocalDateTime.class);
        verify(flightRepository).findOpenFlightsForSearch(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(3L),
                startCaptor.capture(),
                org.mockito.ArgumentMatchers.eq(today.plusDays(1).atStartOfDay()));
        assertThat(startCaptor.getValue()).isAfterOrEqualTo(before);
    }

    @Test
    @DisplayName("getPublicById: API chi tiết chuyến công khai không làm lộ danh sách hành khách")
    void getPublicById_chiTietCongKhai_khongLoDanhSachHanhKhach() {
        Flight flight = existingFlight(55L, "VN165");
        flight.setSalesStatus(SalesStatus.OPEN);
        flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(flightSeatRepository.countByFlightId(55L)).thenReturn(180L);
        when(flightSeatRepository.countByFlightIdAndStatus(55L, FlightSeatStatus.AVAILABLE)).thenReturn(150L);
        when(flightFareService.getPricedFares(55L)).thenReturn(List.of());

        var detail = service.getPublicById(55L);
        assertThat(detail.passengers()).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("list: nạp seatCapacity và availableSeats bằng 1 câu query gom nhóm, tránh N+1")
    void list_nhieuChuyenBay_napTonGhe1CauQueryKhongN1() {
        Flight f1 = existingFlight(55L, "VN165");
        Flight f2 = existingFlight(56L, "VN166"); // chưa sinh flight_seats → fallback aircraft.seatCapacity (180)

        FlightSeatRepository.FlightSeatSummary sum1 = mock(FlightSeatRepository.FlightSeatSummary.class);
        when(sum1.getFlightId()).thenReturn(55L);
        when(sum1.getTotalSeats()).thenReturn(180L);
        when(sum1.getAvailableSeats()).thenReturn(124L);

        when(flightRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(f1, f2)));
        when(flightSeatRepository.summarizeSeatsByFlightIds(List.of(55L, 56L)))
                .thenReturn(List.of(sum1));

        PageData<FlightResponse> page = service.list(new ListQuery(), null, null, null, null, null, null);

        verify(flightSeatRepository, times(1)).summarizeSeatsByFlightIds(List.of(55L, 56L));
        assertThat(page.items()).hasSize(2);
        assertThat(page.items().get(0).seatCapacity()).isEqualTo(180);
        assertThat(page.items().get(0).availableSeats()).isEqualTo(124);
        assertThat(page.items().get(1).seatCapacity()).isEqualTo(180);
        assertThat(page.items().get(1).availableSeats()).isEqualTo(180);
    }

    @Test
    @DisplayName("getPopularRoutes: map đúng dữ liệu tổng hợp và giới hạn limit/days hợp lệ")
    void getPopularRoutes_mapDuLieuVaGioiHanThamSo() {
        when(flightRepository.findPopularRoutes(any(), any(), any(), anyInt())).thenReturn(List.<Object[]>of(
                new Object[]{
                        "HAN", "Hà Nội", "SGN", "TP. Hồ Chí Minh",
                        "https://images.unsplash.com/sgn", new BigDecimal("1270000.00"),
                        181L, 5L, 125
                }));

        var routes = service.getPopularRoutes(4, 30);
        assertThat(routes).hasSize(1);
        assertThat(routes.get(0).departureAirportCode()).isEqualTo("HAN");
        assertThat(routes.get(0).arrivalCityName()).isEqualTo("TP. Hồ Chí Minh");
        assertThat(routes.get(0).lowestAdultPrice()).isEqualByComparingTo("1270000");
        assertThat(routes.get(0).flightCount()).isEqualTo(181);
        assertThat(routes.get(0).airlineCount()).isEqualTo(5);
        assertThat(routes.get(0).durationMinutes()).isEqualTo(125);

        // Tham số vượt ngưỡng bị kẹp: limit 1–20, days 1–90
        service.getPopularRoutes(100, 1000);
        verify(flightRepository).findPopularRoutes(any(), any(), any(), org.mockito.ArgumentMatchers.eq(20));
    }

    private Flight existingFlight(Long id, String number) {
        Flight f = new Flight();
        f.setId(id);
        f.setFlightNumber(number);
        f.setAirline(airline(1L, "VN"));
        f.setAircraft(aircraft(3L, "VN-A321-05", 180));
        f.setDepartureAirport(airport(1L, "HAN"));
        f.setArrivalAirport(airport(3L, "DAD"));
        f.setScheduledDeparture(LocalDateTime.of(2026, 11, 25, 6, 0));
        f.setScheduledArrival(LocalDateTime.of(2026, 11, 25, 7, 25));
        f.setOperationStatus(FlightOperationStatus.DRAFT);
        f.setSalesStatus(SalesStatus.CLOSED);
        f.setIsDeleted(false);
        return f;
    }

    private Airline airline(Long id, String code) {
        Airline a = new Airline();
        a.setId(id);
        a.setAirlineCode(code);
        a.setAirlineName("Vietnam Airlines");
        a.setIsActive(true);
        a.setIsDeleted(false);
        return a;
    }

    private Aircraft aircraft(Long id, String code, int capacity) {
        Aircraft a = new Aircraft();
        a.setId(id);
        a.setAircraftCode(code);
        a.setModel("Airbus A321neo");
        a.setSeatCapacity(capacity);
        a.setAisleAfter("C");
        a.setIsActive(true);
        a.setIsDeleted(false);
        return a;
    }

    private Airport airport(Long id, String code) {
        City c = new City();
        c.setId(id);
        c.setCityCode(code);
        c.setCityName(code);
        c.setCountry("Việt Nam");
        c.setIsActive(true);
        c.setIsDeleted(false);

        Airport ap = new Airport();
        ap.setId(id);
        ap.setAirportCode(code);
        ap.setAirportName("Sân bay " + code);
        ap.setCity(c);
        ap.setIsActive(true);
        ap.setIsDeleted(false);
        return ap;
    }
}
