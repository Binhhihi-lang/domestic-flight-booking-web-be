package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.response.booking.HoldSeatResponse;
import com.example.domesticflightbookingwebbackend.entity.AircraftSeat;
import com.example.domesticflightbookingwebbackend.entity.Booking;
import com.example.domesticflightbookingwebbackend.entity.BookingSegment;
import com.example.domesticflightbookingwebbackend.entity.BookingStatus;
import com.example.domesticflightbookingwebbackend.entity.FareClass;
import com.example.domesticflightbookingwebbackend.entity.Flight;
import com.example.domesticflightbookingwebbackend.entity.FlightSeat;
import com.example.domesticflightbookingwebbackend.entity.FlightSeatStatus;
import com.example.domesticflightbookingwebbackend.entity.Passenger;
import com.example.domesticflightbookingwebbackend.entity.PassengerType;
import com.example.domesticflightbookingwebbackend.entity.SeatClass;
import com.example.domesticflightbookingwebbackend.entity.SeatHold;
import com.example.domesticflightbookingwebbackend.entity.SeatHoldStatus;
import com.example.domesticflightbookingwebbackend.entity.SeatType;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.repository.BookingRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingSegmentRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightSeatRepository;
import com.example.domesticflightbookingwebbackend.repository.PassengerRepository;
import com.example.domesticflightbookingwebbackend.repository.SeatHoldRepository;
import com.example.domesticflightbookingwebbackend.repository.UserVoucherRepository;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("SeatHoldService — Giữ ghế chống trùng 3 lớp Redis/Atomic SQL, giải phóng quá hạn và confirmAll")
class SeatHoldServiceTest {

    private SeatHoldRepository seatHoldRepository;
    private SeatInventoryService seatInventoryService;
    private FlightSeatRepository flightSeatRepository;
    private BookingRepository bookingRepository;
    private BookingSegmentRepository bookingSegmentRepository;
    private PassengerRepository passengerRepository;
    private UserVoucherRepository userVoucherRepository;
    private PricingService pricingService;
    private StringRedisTemplate stringRedisTemplate;
    private ValueOperations<String, String> valueOperations;
    private NotificationService notificationService;
    private SeatHoldService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        seatHoldRepository = mock(SeatHoldRepository.class);
        seatInventoryService = mock(SeatInventoryService.class);
        flightSeatRepository = mock(FlightSeatRepository.class);
        bookingRepository = mock(BookingRepository.class);
        bookingSegmentRepository = mock(BookingSegmentRepository.class);
        passengerRepository = mock(PassengerRepository.class);
        userVoucherRepository = mock(UserVoucherRepository.class);
        pricingService = mock(PricingService.class);
        stringRedisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        notificationService = mock(NotificationService.class);

        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        service = new SeatHoldService(
                seatHoldRepository,
                seatInventoryService,
                flightSeatRepository,
                bookingRepository,
                bookingSegmentRepository,
                passengerRepository,
                userVoucherRepository,
                pricingService,
                stringRedisTemplate);
        service.setNotificationService(notificationService);
    }

    @Test
    @DisplayName("hold: giữ ghế thành công qua 3 lớp chống trùng và cộng phụ thu vào booking")
    void hold_gheTrongHopLe_giuGheThanhCongVaCongPhuThu() {
        Booking booking = booking(100L, 1L);
        Passenger passenger = passenger(200L, booking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        BookingSegment segment = segment(booking, flight, SeatClass.ECONOMY);
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, new BigDecimal("70000"));

        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));
        when(passengerRepository.findById(200L)).thenReturn(Optional.of(passenger));
        when(flightSeatRepository.findWithDetailsById(900L)).thenReturn(Optional.of(seat));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(100L)).thenReturn(List.of(segment));
        when(seatHoldRepository.findByBookingIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(seatInventoryService.hold(900L)).thenReturn(true);
        when(seatHoldRepository.saveAndFlush(any(SeatHold.class))).thenAnswer(inv -> {
            SeatHold sh = inv.getArgument(0);
            sh.setId(300L);
            return sh;
        });
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1270000.00"));

        HoldSeatResponse res = service.hold(1L, 100L, 200L, 900L);

        assertThat(res.id()).isEqualTo(300L);
        assertThat(res.seatCode()).isEqualTo("7A");
        assertThat(res.surchargeAtBooking()).isEqualByComparingTo("70000.00");
        assertThat(res.status()).isEqualTo("HOLD");
        // Đồng hồ 15 phút CHỈ bắt đầu ở lần giữ ghế đầu tiên, không bắt đầu từ lúc tạo đơn nháp
        assertThat(booking.getPaymentExpiresAt()).isAfter(LocalDateTime.now().plusMinutes(14));
        assertThat(booking.getPaymentExpiresAt()).isBefore(LocalDateTime.now().plusMinutes(16));
        verify(bookingRepository, atLeastOnce()).save(booking);
        verify(seatInventoryService).hold(900L);
    }

    @Test
    @DisplayName("hold: bản nháp DRAFT được chuyển PENDING_PAYMENT và bắt đầu đồng hồ 15 phút")
    void hold_banNhapDraft_chuyenPendingVaBatDauDongHo() {
        Booking booking = booking(100L, 1L);
        booking.setStatus(BookingStatus.DRAFT);
        Passenger passenger = passenger(200L, booking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        BookingSegment segment = segment(booking, flight, SeatClass.ECONOMY);
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, BigDecimal.ZERO);

        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));
        when(passengerRepository.findById(200L)).thenReturn(Optional.of(passenger));
        when(flightSeatRepository.findWithDetailsById(900L)).thenReturn(Optional.of(seat));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(100L)).thenReturn(List.of(segment));
        when(seatHoldRepository.findByBookingIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(seatInventoryService.hold(900L)).thenReturn(true);
        when(seatHoldRepository.saveAndFlush(any(SeatHold.class))).thenAnswer(inv -> {
            SeatHold sh = inv.getArgument(0);
            sh.setId(300L);
            return sh;
        });
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1270000.00"));

        service.hold(1L, 100L, 200L, 900L);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.getPaymentExpiresAt()).isAfter(LocalDateTime.now().plusMinutes(14));
        verify(bookingRepository, atLeastOnce()).save(booking);
    }

    @Test
    @DisplayName("hold: chặn người khác giữ ghế cho đơn đặt vé (chống IDOR — 1003)")
    void hold_khongPhaiChuSoHuuBooking_nem1003ChongIdor() {
        Booking booking = booking(100L, 1L); // Chủ sở hữu là userId=1
        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> service.hold(999L, 100L, 200L, 900L))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("hold: từ chối giữ ghế riêng cho hành khách em bé INFANT (1006)")
    void hold_hanhKhachInfant_nem1006() {
        Booking booking = booking(100L, 1L);
        Passenger infant = passenger(201L, booking, PassengerType.INFANT);

        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));
        when(passengerRepository.findById(201L)).thenReturn(Optional.of(infant));

        assertThatThrownBy(() -> service.hold(1L, 100L, 201L, 900L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("INFANT");
    }

    @Test
    @DisplayName("hold: chặn chọn ghế khoang Business khi đặt vé hạng Economy (1006)")
    void hold_saiKhoangHangVe_nem1006() {
        Booking booking = booking(100L, 1L);
        Passenger passenger = passenger(200L, booking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        BookingSegment ecoSegment = segment(booking, flight, SeatClass.ECONOMY);
        FlightSeat bizSeat = flightSeat(901L, flight, "1A", SeatClass.BUSINESS, BigDecimal.ZERO);

        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));
        when(passengerRepository.findById(200L)).thenReturn(Optional.of(passenger));
        when(flightSeatRepository.findWithDetailsById(901L)).thenReturn(Optional.of(bizSeat));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(100L)).thenReturn(List.of(ecoSegment));

        assertThatThrownBy(() -> service.hold(1L, 100L, 200L, 901L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("khoang");
    }

    @Test
    @DisplayName("hold: từ chối khi Redis distributed lock của ghế đang bị khách khác giữ")
    void hold_redisLockDangBiGiu_nem1006() {
        Booking booking = booking(100L, 1L);
        Passenger passenger = passenger(200L, booking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        BookingSegment segment = segment(booking, flight, SeatClass.ECONOMY);
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, BigDecimal.ZERO);

        when(bookingRepository.findWithUserById(100L)).thenReturn(Optional.of(booking));
        when(passengerRepository.findById(200L)).thenReturn(Optional.of(passenger));
        when(flightSeatRepository.findWithDetailsById(900L)).thenReturn(Optional.of(seat));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(100L)).thenReturn(List.of(segment));
        when(seatHoldRepository.findByBookingIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);

        assertThatThrownBy(() -> service.hold(1L, 100L, 200L, 900L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("đang có khách hàng khác thao tác");
    }

    @Test
    @DisplayName("releaseExpired: quét và giải phóng ghế của đơn quá hạn 15 phút, chuyển booking EXPIRED")
    void releaseExpired_bookingQuaHan15Phut_nhaGheVaChuyenExpired() {
        Booking expiredBooking = booking(100L, 1L);
        expiredBooking.setPaymentExpiresAt(LocalDateTime.now().minusMinutes(1));
        Flight flight = flight(55L, "VN165");
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, BigDecimal.ZERO);
        seat.setStatus(FlightSeatStatus.HOLD);

        SeatHold hold = new SeatHold();
        hold.setId(300L);
        hold.setBooking(expiredBooking);
        hold.setFlightSeat(seat);
        hold.setStatus(SeatHoldStatus.HOLD);

        when(bookingRepository.findByStatusAndPaymentExpiresAtBefore(any(), any()))
                .thenReturn(List.of(expiredBooking));
        when(seatHoldRepository.findByBookingIdAndStatusIn(any(), any()))
                .thenReturn(List.of(hold));
        when(userVoucherRepository.findByBookingId(100L)).thenReturn(Optional.empty());
        when(seatHoldRepository.findByStatusAndHoldExpiresAtBefore(any(), any())).thenReturn(List.of());

        int released = service.releaseExpired();

        assertThat(released).isEqualTo(1);
        assertThat(expiredBooking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(hold.getStatus()).isEqualTo(SeatHoldStatus.RELEASED);
        verify(seatInventoryService).release(900L);
        verify(notificationService).notify(
                any(), any(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("releaseExpired: đơn PENDING_PAYMENT quá 15 phút dù chưa giữ ghế vẫn chuyển ngay sang EXPIRED")
    void releaseExpired_donChuaGiuGheQuaHan15Phut_chuyenNgaySangExpired() {
        Booking expiredBooking = booking(101L, 1L);
        expiredBooking.setPaymentExpiresAt(LocalDateTime.now().minusMinutes(1));
        expiredBooking.setCreatedAt(LocalDateTime.now().minusMinutes(16));

        when(bookingRepository.findByStatusAndPaymentExpiresAtBefore(any(), any()))
                .thenReturn(List.of(expiredBooking));
        when(seatHoldRepository.findByBookingIdAndStatusIn(101L, List.of(SeatHoldStatus.HOLD)))
                .thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(101L)).thenReturn(Optional.empty());
        when(seatHoldRepository.findByStatusAndHoldExpiresAtBefore(any(), any())).thenReturn(List.of());

        int released = service.releaseExpired();

        assertThat(released).isEqualTo(0);
        assertThat(expiredBooking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(bookingRepository).save(expiredBooking);
        verify(notificationService).notify(
                any(), any(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("releaseExpired: bản nháp DRAFT bỏ dở quá 24 giờ chuyển EXPIRED và giữ lịch sử")
    void releaseExpired_banNhapBoDoQua24Gio_chuyenExpired() {
        Booking staleDraft = booking(103L, 1L);
        staleDraft.setStatus(BookingStatus.DRAFT);
        staleDraft.setUpdatedAt(LocalDateTime.now().minusHours(25));

        when(bookingRepository.findByStatusAndPaymentExpiresAtBefore(any(), any())).thenReturn(List.of());
        when(bookingRepository.findByStatusAndUpdatedAtBefore(any(), any()))
                .thenReturn(List.of(staleDraft));
        when(seatHoldRepository.findByBookingIdAndStatusIn(103L, List.of(SeatHoldStatus.HOLD)))
                .thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(103L)).thenReturn(Optional.empty());
        when(seatHoldRepository.findByStatusAndHoldExpiresAtBefore(any(), any())).thenReturn(List.of());

        int released = service.releaseExpired();

        assertThat(released).isZero();
        assertThat(staleDraft.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(staleDraft.getCancelReason()).contains("Bỏ dở");
        verify(bookingRepository).save(staleDraft);
        verify(notificationService, never()).notify(any(), any(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("hold: từ chối khi đơn PENDING_PAYMENT đã quá hạn 15 phút")
    void hold_donDaQuaHan15Phut_nemBusinessException() {
        Booking expiredBooking = booking(102L, 1L);
        expiredBooking.setPaymentExpiresAt(LocalDateTime.now().minusSeconds(10));
        Passenger passenger = passenger(200L, expiredBooking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, BigDecimal.ZERO);

        when(bookingRepository.findWithUserById(102L)).thenReturn(Optional.of(expiredBooking));
        when(passengerRepository.findById(200L)).thenReturn(Optional.of(passenger));
        when(flightSeatRepository.findWithDetailsById(900L)).thenReturn(Optional.of(seat));

        assertThatThrownBy(() -> service.hold(1L, 102L, 200L, 900L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hết thời hạn thanh toán 15 phút");
    }

    @Test
    @DisplayName("confirmAll: tự gán ghế trống bằng atomic update mà không save đè entity stale")
    void confirmAll_khachChuaChonGhe_tuGanGheBangAtomicKhongSaveDe() {
        Booking booking = booking(100L, 1L);
        Passenger passenger = passenger(200L, booking, PassengerType.ADULT);
        Flight flight = flight(55L, "VN165");
        BookingSegment segment = segment(booking, flight, SeatClass.ECONOMY);
        FlightSeat seat = flightSeat(900L, flight, "7A", SeatClass.ECONOMY, BigDecimal.ZERO);

        when(seatHoldRepository.findByBookingIdAndStatusIn(any(), any())).thenReturn(List.of());
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(100L)).thenReturn(List.of(segment));
        when(passengerRepository.findByBookingIdOrderByIdAsc(100L)).thenReturn(List.of(passenger));
        when(bookingRepository.findById(100L)).thenReturn(Optional.of(booking));
        when(flightSeatRepository.findByFlightId(55L)).thenReturn(List.of(seat));
        when(flightSeatRepository.bookSeatAtomically(900L)).thenReturn(1);

        service.confirmAll(100L);

        assertThat(seat.getStatus()).isEqualTo(FlightSeatStatus.AVAILABLE);
        verify(flightSeatRepository, never()).save(seat);
        ArgumentCaptor<SeatHold> holdCaptor = ArgumentCaptor.forClass(SeatHold.class);
        verify(seatHoldRepository).save(holdCaptor.capture());
        assertThat(holdCaptor.getValue().getStatus()).isEqualTo(SeatHoldStatus.CONFIRMED);
        assertThat(holdCaptor.getValue().getFlightSeat()).isSameAs(seat);
    }

    private Booking booking(Long id, Long userId) {
        User u = new User();
        u.setId(userId);

        Booking b = new Booking();
        b.setId(id);
        b.setBookingCode("X7K2MP");
        b.setUser(u);
        b.setStatus(BookingStatus.PENDING_PAYMENT);
        return b;
    }

    private Passenger passenger(Long id, Booking booking, PassengerType type) {
        Passenger p = new Passenger();
        p.setId(id);
        p.setBooking(booking);
        p.setFullName("Nguyễn Văn An");
        p.setPassengerType(type);
        return p;
    }

    private Flight flight(Long id, String number) {
        Flight f = new Flight();
        f.setId(id);
        f.setFlightNumber(number);
        return f;
    }

    private BookingSegment segment(Booking booking, Flight flight, SeatClass cabin) {
        FareClass fc = new FareClass();
        fc.setId(2L);
        fc.setFareClassCode("VN_ECON_FLEX");
        fc.setSeatClass(cabin);

        BookingSegment s = new BookingSegment();
        s.setBooking(booking);
        s.setFlight(flight);
        s.setFareClass(fc);
        return s;
    }

    private FlightSeat flightSeat(Long id, Flight flight, String code, SeatClass cabin, BigDecimal surcharge) {
        SeatType st = new SeatType();
        st.setId(1L);
        st.setSeatTypeCode("ECO_FRONT");
        st.setSeatTypeName("Ghế hàng đầu");
        st.setSeatClass(cabin);

        AircraftSeat as = new AircraftSeat();
        as.setId(10L);
        as.setSeatType(st);

        FlightSeat fs = new FlightSeat();
        fs.setId(id);
        fs.setFlight(flight);
        fs.setAircraftSeat(as);
        fs.setSeatCode(code);
        fs.setStatus(FlightSeatStatus.AVAILABLE);
        fs.setSeatSurcharge(surcharge);
        return fs;
    }
}
