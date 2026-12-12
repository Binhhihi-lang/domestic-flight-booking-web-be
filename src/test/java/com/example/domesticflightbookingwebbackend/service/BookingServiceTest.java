package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.booking.BookingRequest;
import com.example.domesticflightbookingwebbackend.dto.request.booking.CancelBookingRequest;
import com.example.domesticflightbookingwebbackend.dto.response.booking.BookingDetailResponse;
import com.example.domesticflightbookingwebbackend.entity.Aircraft;
import com.example.domesticflightbookingwebbackend.entity.Airline;
import com.example.domesticflightbookingwebbackend.entity.Airport;
import com.example.domesticflightbookingwebbackend.entity.Booking;
import com.example.domesticflightbookingwebbackend.entity.BookingSegment;
import com.example.domesticflightbookingwebbackend.entity.BookingStatus;
import com.example.domesticflightbookingwebbackend.entity.City;
import com.example.domesticflightbookingwebbackend.entity.ETicket;
import com.example.domesticflightbookingwebbackend.entity.ETicketStatus;
import com.example.domesticflightbookingwebbackend.entity.FareClass;
import com.example.domesticflightbookingwebbackend.entity.FareRule;
import com.example.domesticflightbookingwebbackend.entity.Flight;
import com.example.domesticflightbookingwebbackend.entity.FlightOperationStatus;
import com.example.domesticflightbookingwebbackend.entity.SalesStatus;
import com.example.domesticflightbookingwebbackend.entity.SeatClass;
import com.example.domesticflightbookingwebbackend.entity.TripType;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.entity.UserVoucher;
import com.example.domesticflightbookingwebbackend.entity.UserVoucherStatus;
import com.example.domesticflightbookingwebbackend.entity.Voucher;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.repository.BaggageOptionRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingBaggageRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingSegmentRepository;
import com.example.domesticflightbookingwebbackend.repository.ETicketRepository;
import com.example.domesticflightbookingwebbackend.repository.FareClassRepository;
import com.example.domesticflightbookingwebbackend.repository.FareRuleRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightRepository;
import com.example.domesticflightbookingwebbackend.repository.PassengerRepository;
import com.example.domesticflightbookingwebbackend.repository.SeatHoldRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.UserVoucherRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("BookingService — Đặt chỗ, kiểm tra độ tuổi, snapshot giá và hủy vé")
class BookingServiceTest {

    private BookingRepository bookingRepository;
    private BookingSegmentRepository bookingSegmentRepository;
    private PassengerRepository passengerRepository;
    private SeatHoldRepository seatHoldRepository;
    private BookingBaggageRepository bookingBaggageRepository;
    private BaggageOptionRepository baggageOptionRepository;
    private ETicketRepository eTicketRepository;
    private FlightRepository flightRepository;
    private FareClassRepository fareClassRepository;
    private FareRuleRepository fareRuleRepository;
    private UserRepository userRepository;
    private UserVoucherRepository userVoucherRepository;
    private PricingService pricingService;
    private SeatHoldService seatHoldService;
    private NotificationService notificationService;
    private BookingService service;

    @BeforeEach
    void setUp() {
        bookingRepository = mock(BookingRepository.class);
        bookingSegmentRepository = mock(BookingSegmentRepository.class);
        passengerRepository = mock(PassengerRepository.class);
        seatHoldRepository = mock(SeatHoldRepository.class);
        bookingBaggageRepository = mock(BookingBaggageRepository.class);
        baggageOptionRepository = mock(BaggageOptionRepository.class);
        eTicketRepository = mock(ETicketRepository.class);
        flightRepository = mock(FlightRepository.class);
        fareClassRepository = mock(FareClassRepository.class);
        fareRuleRepository = mock(FareRuleRepository.class);
        userRepository = mock(UserRepository.class);
        userVoucherRepository = mock(UserVoucherRepository.class);
        pricingService = mock(PricingService.class);
        seatHoldService = mock(SeatHoldService.class);
        notificationService = mock(NotificationService.class);

        service = new BookingService(
                bookingRepository,
                bookingSegmentRepository,
                passengerRepository,
                seatHoldRepository,
                bookingBaggageRepository,
                baggageOptionRepository,
                eTicketRepository,
                flightRepository,
                fareClassRepository,
                fareRuleRepository,
                userRepository,
                userVoucherRepository,
                pricingService,
                seatHoldService);
        service.setNotificationService(notificationService);
    }

    @Test
    @DisplayName("create: đặt vé một chiều hợp lệ tạo bản nháp DRAFT, chưa chạy đồng hồ thanh toán")
    void create_motChieuHopLe_taoDraftChuaCoHanThanhToan() {
        User user = user(1L);
        Flight flight = openFlight(55L, "VN165");
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(bookingRepository.existsByBookingCode(any())).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) {
                b.setId(1049L);
            }
            return b;
        });
        when(passengerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(fareRuleRepository.findActiveRulesByFareClassId(any(), any())).thenReturn(List.of(rule));
        when(pricingService.priceSegmentWithBestPromotion(any(), any(), any(), any()))
                .thenReturn(new PricingService.SegmentPricingResult(
                        new BigDecimal("1290000.00"),
                        new BigDecimal("1290000.00"),
                        null,
                        BigDecimal.ZERO));
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1290000.00"));
        when(bookingSegmentRepository.save(any(BookingSegment.class))).thenAnswer(inv -> {
            BookingSegment s = inv.getArgument(0);
            s.setId(500L);
            return s;
        });
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L))
                .thenAnswer(inv -> {
                    BookingSegment s = new BookingSegment();
                    s.setId(500L);
                    s.setSegmentOrder(1);
                    s.setFlight(flight);
                    s.setFareClass(fc);
                    s.setFareRule(rule);
                    s.setFareAmountAtBooking(new BigDecimal("1290000.00"));
                    s.setPromotionDiscountAmount(BigDecimal.ZERO);
                    s.setCurrency("VND");
                    return List.of(s);
                });
        when(passengerRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(1049L)).thenReturn(Optional.empty());

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Nguyễn Văn An", "MALE", LocalDate.of(1990, 3, 12),
                        "ADULT", "079190001234", "0901234567", "an.nguyen@example.com")),
                null);

        BookingDetailResponse res = service.create(1L, req);

        assertThat(res.id()).isEqualTo(1049L);
        assertThat(res.status()).isEqualTo("DRAFT");
        assertThat(res.bookingCode()).hasSize(6);
        assertThat(res.totalAmount()).isEqualByComparingTo("1290000.00");
        assertThat(res.paymentExpiresAt()).isNull();
        assertThat(res.paymentExpiresInSeconds()).isNull();
        assertThat(res.agencyContact().hotline()).isEqualTo("1900 1234");
    }

    @Test
    @DisplayName("create: khách đã có bản nháp DRAFT thì ghi đè, không sinh thêm đơn")
    void create_daCoBanNhap_ghiDeKhongTaoThemDon() {
        User user = user(1L);
        Flight flight = openFlight(55L, "VN165");
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        Booking draft = new Booking();
        draft.setId(1049L);
        draft.setBookingCode("DRAFT1");
        draft.setOrderCode("DH170000001049");
        draft.setUser(user);
        draft.setStatus(BookingStatus.DRAFT);
        draft.setTripType(TripType.ONE_WAY);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(bookingRepository.findByUserIdAndStatusOrderByUpdatedAtDesc(1L, BookingStatus.DRAFT))
                .thenReturn(List.of(draft));
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(passengerRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(1049L)).thenReturn(Optional.empty());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passengerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(fareRuleRepository.findActiveRulesByFareClassId(any(), any())).thenReturn(List.of(rule));
        when(pricingService.priceSegmentWithBestPromotion(any(), any(), any(), any()))
                .thenReturn(new PricingService.SegmentPricingResult(
                        new BigDecimal("1290000.00"),
                        new BigDecimal("1290000.00"),
                        null,
                        BigDecimal.ZERO));
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1290000.00"));
        when(bookingSegmentRepository.save(any(BookingSegment.class))).thenAnswer(inv -> {
            BookingSegment s = inv.getArgument(0);
            s.setId(500L);
            return s;
        });

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Nguyễn Văn An", "MALE", LocalDate.of(1990, 3, 12),
                        "ADULT", "079190001234", "0901234567", "an.nguyen@example.com")),
                null);

        BookingDetailResponse res = service.create(1L, req);

        assertThat(res.id()).isEqualTo(1049L);
        assertThat(res.status()).isEqualTo("DRAFT");
        // Không sinh mã đơn mới -> chứng minh dùng lại dòng bản nháp cũ.
        verify(bookingRepository, org.mockito.Mockito.never()).existsByBookingCode(any());
    }

    @Test
    @DisplayName("create: tự động chuyển đơn chờ thanh toán quá hạn 15 phút sang EXPIRED và cho phép đặt đơn mới")
    void create_donChoThanhToanCuDaQuaHan15Phut_chuyenExpiredVaTaoDonMoi() {
        User u = user(1L);
        Booking overdue = new Booking();
        overdue.setId(900L);
        overdue.setBookingCode("OLD999");
        overdue.setOrderCode("DH1700000000999");
        overdue.setStatus(BookingStatus.PENDING_PAYMENT);
        overdue.setPaymentExpiresAt(LocalDateTime.now().minusMinutes(2));

        Flight flight = openFlight(55L, "VN165");
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(bookingRepository.findByUserIdAndStatus(1L, BookingStatus.PENDING_PAYMENT))
                .thenReturn(List.of(overdue));
        when(bookingRepository.existsByBookingCode(any())).thenReturn(false);
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(fareRuleRepository.findActiveRulesByFareClassId(any(), any())).thenReturn(List.of(rule));
        when(pricingService.priceSegmentWithBestPromotion(any(), any(), any(), any()))
                .thenReturn(new PricingService.SegmentPricingResult(
                        new BigDecimal("1490000.00"), new BigDecimal("1290000.00"), null, new BigDecimal("200000.00")));
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1290000.00"));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(1050L);
            return b;
        });
        when(bookingSegmentRepository.save(any(BookingSegment.class))).thenAnswer(inv -> {
            BookingSegment s = inv.getArgument(0);
            s.setId(501L);
            return s;
        });
        when(passengerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1050L))
                .thenAnswer(inv -> {
                    BookingSegment s = new BookingSegment();
                    s.setId(501L);
                    s.setSegmentOrder(1);
                    s.setFlight(flight);
                    s.setFareClass(fc);
                    s.setFareRule(rule);
                    s.setFareAmountAtBooking(new BigDecimal("1490000.00"));
                    s.setPromotionDiscountAmount(new BigDecimal("200000.00"));
                    s.setCurrency("VND");
                    return List.of(s);
                });
        when(passengerRepository.findByBookingIdOrderByIdAsc(1050L)).thenReturn(List.of());
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(1050L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(1050L)).thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(1050L)).thenReturn(Optional.empty());

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Nguyễn Văn An", "MALE", LocalDate.of(1990, 3, 12),
                        "ADULT", "079190001234", "0901234567", "an.nguyen@example.com")),
                null);

        BookingDetailResponse res = service.create(1L, req);

        assertThat(res.id()).isEqualTo(1050L);
        assertThat(res.status()).isEqualTo("DRAFT");
        verify(seatHoldService).expireBooking(org.mockito.ArgumentMatchers.eq(overdue), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("create: ném lỗi 1006 khi số lượng em bé INFANT vượt quá số người lớn")
    void create_soEmBeVuotSoNguoiLon_nem1006() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(
                        new BookingRequest.PassengerItem("Người lớn 1", "MALE", LocalDate.of(1990, 1, 1), "ADULT", null, null, null),
                        new BookingRequest.PassengerItem("Em bé 1", "MALE", LocalDate.of(2025, 6, 1), "INFANT", null, null, null),
                        new BookingRequest.PassengerItem("Em bé 2", "FEMALE", LocalDate.of(2025, 8, 1), "INFANT", null, null, null)
                ),
                null);

        assertThatThrownBy(() -> service.create(1L, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("INFANT");
    }

    @Test
    @DisplayName("create: chặn tạo đơn trùng chuyến bay khi đang có đơn PENDING_PAYMENT (chống ôm ghế)")
    void create_daCoDonChoThanhToanCungChuyen_nem1006ChongOmGhe() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        Booking pending = new Booking();
        pending.setId(900L);
        pending.setBookingCode("OLD123");
        pending.setOrderCode("DH1700000000000");
        pending.setStatus(BookingStatus.PENDING_PAYMENT);
        pending.setPaymentExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(bookingRepository.findByUserIdAndStatus(1L, BookingStatus.PENDING_PAYMENT))
                .thenReturn(List.of(pending));

        Flight flight = openFlight(55L, "VN165");
        FareClass fc = fareClass(2L, flight.getAirline());
        BookingSegment seg = new BookingSegment();
        seg.setId(500L);
        seg.setBooking(pending);
        seg.setFlight(flight);
        seg.setFareClass(fc);
        when(bookingSegmentRepository.findByBookingIdInOrderBySegmentOrderAsc(List.of(900L)))
                .thenReturn(List.of(seg));

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Nguyễn Văn An", "MALE", LocalDate.of(1990, 3, 12),
                        "ADULT", null, null, null)),
                null);

        assertThatThrownBy(() -> service.create(1L, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("DH1700000000000");
    }

    @Test
    @DisplayName("getSelf: chặn truy cập đơn đặt vé của người dùng khác (chống IDOR — 1003)")
    void getSelf_truyCapBookingNguoiKhac_nem1003ChongIdor() {
        Booking otherUserBooking = new Booking();
        otherUserBooking.setId(1049L);
        otherUserBooking.setUser(user(2L)); // Chủ sở hữu là userId=2

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(otherUserBooking));

        assertThatThrownBy(() -> service.getSelf(1L, 1049L))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("startCheckout: bản nháp DRAFT chuyển PENDING_PAYMENT, đặt hạn 15 phút và idempotent")
    void startCheckout_donNhapChuaCoHan_datHan15PhutVaIdempotent() {
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(user(1L));
        booking.setStatus(BookingStatus.DRAFT);
        booking.setTripType(TripType.ONE_WAY);
        booking.setTotalAmount(new BigDecimal("1290000.00"));
        booking.setCurrency("VND");

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of());
        when(passengerRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(1049L)).thenReturn(Optional.empty());

        var first = service.startCheckout(1L, 1049L);

        assertThat(first.status()).isEqualTo("PENDING_PAYMENT");
        assertThat(first.paymentExpiresAt()).isNotNull();
        assertThat(first.paymentExpiresInSeconds()).isPositive();
        verify(bookingRepository).save(booking);

        LocalDateTime fixedExpiry = booking.getPaymentExpiresAt();
        var second = service.startCheckout(1L, 1049L);

        assertThat(second.paymentExpiresAt()).isEqualTo(fixedExpiry);
        verify(bookingRepository).save(booking);
    }

    @Test
    @DisplayName("cancel: hủy đơn PENDING_PAYMENT giải phóng ghế, hủy vé, hoàn trả voucher và không tự hoàn tiền")
    void cancel_donPendingPayment_nhaGheHuyVeTraVoucherVaKhongTuHoanTien() {
        User u = user(1L);
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(u);
        booking.setTripType(TripType.ONE_WAY);
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setTotalAmount(new BigDecimal("2959000.00"));

        Flight flight = openFlight(55L, "VN165");
        flight.setScheduledDeparture(LocalDateTime.now().plusDays(3));
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        BookingSegment seg = new BookingSegment();
        seg.setId(500L);
        seg.setBooking(booking);
        seg.setFlight(flight);
        seg.setFareClass(fc);
        seg.setFareRule(rule);
        seg.setSegmentOrder(1);
        seg.setFareAmountAtBooking(new BigDecimal("2959000.00"));
        seg.setPromotionDiscountAmount(BigDecimal.ZERO);

        ETicket ticket = new ETicket();
        ticket.setId(700L);
        ticket.setStatus(ETicketStatus.ISSUED);

        Voucher v = new Voucher();
        v.setId(5L);
        v.setVoucherCode("BAYHE2026");
        v.setVoucherName("Giảm 200k");

        UserVoucher uv = new UserVoucher();
        uv.setId(88L);
        uv.setVoucher(v);
        uv.setBooking(booking);
        uv.setStatus(UserVoucherStatus.RESERVED);
        uv.setExpiresAt(LocalDateTime.now().plusDays(10));

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of(seg));
        when(eTicketRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of(ticket));
        when(userVoucherRepository.findByBookingId(1049L)).thenReturn(Optional.of(uv));
        when(passengerRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(1049L)).thenReturn(List.of());

        BookingDetailResponse res = service.cancel(1L, 1049L, new CancelBookingRequest("Đổi kế hoạch công tác"));

        assertThat(res.status()).isEqualTo("CANCELLED");
        assertThat(res.cancelReason()).isEqualTo("Đổi kế hoạch công tác");
        assertThat(res.cancelledAt()).isNotNull();
        verify(seatHoldService).releaseAllForBooking(1049L);
        assertThat(ticket.getStatus()).isEqualTo(ETicketStatus.CANCELLED);
        assertThat(uv.getStatus()).isEqualTo(UserVoucherStatus.AVAILABLE);
        assertThat(uv.getBooking()).isNull();
        // Vẫn trả kèm chính sách hoàn vé tham khảo và thông tin liên hệ đại lý
        assertThat(res.segments().get(0).fareRule().refundPercent()).isEqualByComparingTo("90");
        assertThat(res.agencyContact().supportEmail()).isEqualTo("hotro@vinafly.vn");
    }

    @Test
    @DisplayName("cancel: từ chối hủy đơn đã ở trạng thái hết hạn EXPIRED (1006)")
    void cancel_donDaHetHan_nem1006VaKhongChoHuy() {
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(user(1L));
        booking.setStatus(BookingStatus.EXPIRED);
        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> service.cancel(1L, 1049L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("EXPIRED");
    }

    @Test
    @DisplayName("cancel: từ chối hủy đơn khi chuyến bay đã quá giờ khởi hành (1006)")
    void cancel_sauGioKhoiHanh_nem1006VaKhongChoHuy() {
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(user(1L));
        booking.setStatus(BookingStatus.CONFIRMED);

        Flight flight = openFlight(55L, "VN165");
        flight.setScheduledDeparture(LocalDateTime.now().minusHours(2));
        BookingSegment seg = new BookingSegment();
        seg.setId(500L);
        seg.setBooking(booking);
        seg.setFlight(flight);

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of(seg));

        assertThatThrownBy(() -> service.cancel(1L, 1049L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("khởi hành");
    }

    @Test
    @DisplayName("cancel: hủy đơn CONFIRMED đúng hạn nhả ghế, hủy vé và gửi thông báo cho khách cùng nhân viên kèm lý do")
    void cancel_confirmedDungHan_huyVeNhaGheVaGuiThongBaoKemLyDo() {
        User u = user(1L);
        Booking booking = new Booking();
        booking.setId(2050L);
        booking.setBookingCode("PNR999");
        booking.setOrderCode("DH2050");
        booking.setUser(u);
        booking.setTripType(TripType.ONE_WAY);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setTotalAmount(new BigDecimal("2500000.00"));
        booking.setPaymentExpiresAt(LocalDateTime.now().plusMinutes(15));

        Flight flight = openFlight(55L, "9G401_20260701");
        flight.setScheduledDeparture(LocalDateTime.now().plusDays(2));
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        BookingSegment seg = new BookingSegment();
        seg.setId(501L);
        seg.setBooking(booking);
        seg.setFlight(flight);
        seg.setFareClass(fc);
        seg.setFareRule(rule);
        seg.setSegmentOrder(1);
        seg.setFareAmountAtBooking(new BigDecimal("2500000.00"));
        seg.setPromotionDiscountAmount(BigDecimal.ZERO);

        ETicket ticket = new ETicket();
        ticket.setId(701L);
        ticket.setStatus(ETicketStatus.ISSUED);

        when(bookingRepository.findWithUserById(2050L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(2050L)).thenReturn(List.of(seg));
        when(eTicketRepository.findByBookingIdOrderByIdAsc(2050L)).thenReturn(List.of(ticket));
        when(userVoucherRepository.findByBookingId(2050L)).thenReturn(Optional.empty());
        when(passengerRepository.findByBookingIdOrderByIdAsc(2050L)).thenReturn(List.of());
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(2050L)).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(2050L)).thenReturn(List.of());

        BookingDetailResponse res = service.cancel(1L, 2050L, new CancelBookingRequest("Bận việc gia đình đột xuất"));

        assertThat(res.status()).isEqualTo("CANCELLED");
        assertThat(res.cancelReason()).isEqualTo("Bận việc gia đình đột xuất");
        assertThat(ticket.getStatus()).isEqualTo(ETicketStatus.CANCELLED);
        verify(seatHoldService).releaseAllForBooking(2050L);
        verify(notificationService).notify(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.BOOKING_CANCELLED),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.contains("Bận việc gia đình đột xuất"),
                org.mockito.ArgumentMatchers.eq("/account/bookings/2050"),
                org.mockito.ArgumentMatchers.eq("booking:2050:cancelled"));
        verify(notificationService).notifyStaffAndAdmins(
                org.mockito.ArgumentMatchers.eq(com.example.domesticflightbookingwebbackend.entity.NotificationType.BOOKING_CANCELLED),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.contains("Bận việc gia đình đột xuất"),
                org.mockito.ArgumentMatchers.eq("/admin/bookings/2050"),
                org.mockito.ArgumentMatchers.eq("booking:2050:cancelled"));
    }

    @Test
    @DisplayName("cancel: bắt buộc nhập lý do hủy vé khi hủy đơn CONFIRMED")
    void cancel_thieuLyDoHuyVe_nemBusinessException() {
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(user(1L));
        booking.setStatus(BookingStatus.CONFIRMED);

        Flight flight = openFlight(55L, "VN165");
        flight.setScheduledDeparture(LocalDateTime.now().plusDays(2));
        BookingSegment seg = new BookingSegment();
        seg.setId(500L);
        seg.setBooking(booking);
        seg.setFlight(flight);

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of(seg));

        assertThatThrownBy(() -> service.cancel(1L, 1049L, new CancelBookingRequest("   ")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("lý do hủy vé");
    }

    @Test
    @DisplayName("cancel: từ chối hủy đơn dù có lý do nếu chuyến bay đã khởi hành")
    void cancel_quaGioKhoiHanhCoLyDo_nemBusinessException() {
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(user(1L));
        booking.setStatus(BookingStatus.CONFIRMED);

        Flight flight = openFlight(55L, "VN165");
        flight.setScheduledDeparture(LocalDateTime.now().minusMinutes(30));
        BookingSegment seg = new BookingSegment();
        seg.setId(500L);
        seg.setBooking(booking);
        seg.setFlight(flight);

        when(bookingRepository.findWithUserById(1049L)).thenReturn(Optional.of(booking));
        when(bookingSegmentRepository.findByBookingIdOrderBySegmentOrderAsc(1049L)).thenReturn(List.of(seg));

        assertThatThrownBy(() -> service.cancel(1L, 1049L, new CancelBookingRequest("Bận đột xuất")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("khởi hành");
    }

    @Test
    @DisplayName("create: kiểm tra đúng ngưỡng độ tuổi hành khách ADULT (>=12), CHILD (2-11), INFANT (<2)")
    void create_ngaySinhSaiDoTuoi_nemBusinessException() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L)));

        BookingRequest adultTooYoung = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Bé An", "MALE", LocalDate.now().minusYears(8), "CHILD".equals("ADULT") ? "CHILD" : "ADULT",
                        null, "0901234567", "an@example.com")),
                null);
        assertThatThrownBy(() -> service.create(1L, adultTooYoung))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("12 tuổi trở lên");

        BookingRequest childTooOld = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(
                        new BookingRequest.PassengerItem(
                                "Người Lớn", "MALE", LocalDate.now().minusYears(30), "ADULT",
                                null, "0901234567", "an@example.com"),
                        new BookingRequest.PassengerItem(
                                "Trẻ Quá Tuổi", "FEMALE", LocalDate.now().minusYears(13), "CHILD",
                                null, null, null)),
                null);
        assertThatThrownBy(() -> service.create(1L, childTooOld))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("2 đến 11 tuổi");

        BookingRequest infantTooOld = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(
                        new BookingRequest.PassengerItem(
                                "Người Lớn", "MALE", LocalDate.now().minusYears(30), "ADULT",
                                null, "0901234567", "an@example.com"),
                        new BookingRequest.PassengerItem(
                                "Em Bé Quá Tuổi", "FEMALE", LocalDate.now().minusYears(3), "INFANT",
                                null, null, null)),
                null);
        assertThatThrownBy(() -> service.create(1L, infantTooOld))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("dưới 2 tuổi");

        BookingRequest futureDob = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Tương Lai", "MALE", LocalDate.now().plusDays(10), "ADULT",
                        null, "0901234567", "an@example.com")),
                null);
        assertThatThrownBy(() -> service.create(1L, futureDob))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tương lai");

        BookingRequest over120 = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Quá Tuổi", "MALE", LocalDate.now().minusYears(125), "ADULT",
                        null, "0901234567", "an@example.com")),
                null);
        assertThatThrownBy(() -> service.create(1L, over120))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("120");
    }

    @Test
    @DisplayName("create: đơn cũ giữ nguyên snapshot giá vé khi giá chuyến bay thay đổi ở đơn sau")
    void create_thayDoiGiaVe_giuSnapshotDonCuVaTinhGiaMoiDonSau() {
        User user = user(1L);
        Flight flight = openFlight(55L, "VN165");
        FareClass fc = fareClass(2L, flight.getAirline());
        FareRule rule = fareRule(10L, fc);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(flightRepository.findWithDetailsById(55L)).thenReturn(Optional.of(flight));
        when(fareClassRepository.findById(2L)).thenReturn(Optional.of(fc));
        when(fareRuleRepository.findActiveRulesByFareClassId(any(), any())).thenReturn(List.of(rule));
        when(bookingRepository.existsByBookingCode(any())).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(3001L);
            return b;
        });
        when(bookingSegmentRepository.save(any(BookingSegment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(passengerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(seatHoldRepository.findByBookingIdOrderByIdAsc(any())).thenReturn(List.of());
        when(bookingBaggageRepository.findByBookingIdOrderByIdAsc(any())).thenReturn(List.of());
        when(userVoucherRepository.findByBookingId(any())).thenReturn(Optional.empty());

        BookingRequest req = new BookingRequest(
                "ONE_WAY",
                List.of(new BookingRequest.SegmentItem(55L, 2L, 1)),
                List.of(new BookingRequest.PassengerItem(
                        "Nguyễn Văn An", "MALE", LocalDate.of(1995, 4, 12), "ADULT",
                        "001195012345", "0901234567", "an@example.com")),
                null);

        // Lần 1: giá 1.000.000đ
        when(pricingService.priceSegmentWithBestPromotion(any(), any(), any(), any()))
                .thenReturn(new PricingService.SegmentPricingResult(
                        new BigDecimal("1000000.00"),
                        new BigDecimal("1000000.00"),
                        null,
                        BigDecimal.ZERO));
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1000000.00"));
        BookingDetailResponse firstBooking = service.create(1L, req);

        // Lần 2: giá tăng lên 1.500.000đ -> đơn mới tính 1.500.000đ, đơn cũ vẫn snapshot 1.000.000đ
        when(pricingService.priceSegmentWithBestPromotion(any(), any(), any(), any()))
                .thenReturn(new PricingService.SegmentPricingResult(
                        new BigDecimal("1500000.00"),
                        new BigDecimal("1500000.00"),
                        null,
                        BigDecimal.ZERO));
        when(pricingService.computeTotal(any())).thenReturn(new BigDecimal("1500000.00"));
        BookingDetailResponse secondBooking = service.create(1L, req);

        assertThat(firstBooking.fareAmount()).isEqualByComparingTo("1000000.00");
        assertThat(secondBooking.fareAmount()).isEqualByComparingTo("1500000.00");
    }

    @Test
    @DisplayName("listSelf: mặc định sắp xếp danh sách đơn đặt vé theo createdAt giảm dần")
    void listSelf_macDinh_sapXepCreatedAtGiamDan() {
        when(bookingRepository.findAll(
                org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<Booking>>any(),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));

        service.listSelf(1L, new com.example.domesticflightbookingwebbackend.common.ListQuery(), null);

        var pageableCaptor = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(bookingRepository).findAll(
                org.mockito.ArgumentMatchers.<org.springframework.data.jpa.domain.Specification<Booking>>any(),
                pageableCaptor.capture());

        var sortOrder = pageableCaptor.getValue().getSort().getOrderFor("createdAt");
        assertThat(sortOrder).isNotNull();
        assertThat(sortOrder.getDirection()).isEqualTo(org.springframework.data.domain.Sort.Direction.DESC);
    }

    @Test
    @DisplayName("lookupPublic: sai email tra cứu PNR ném ResourceNotFoundException (1004)")
    void lookupPublic_saiEmailTraCuu_nemResourceNotFound() {
        User u = user(1L);
        Booking booking = new Booking();
        booking.setId(1049L);
        booking.setBookingCode("X7K2MP");
        booking.setUser(u);

        when(bookingRepository.findWithUserByBookingCodeIgnoreCase("X7K2MP")).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> service.lookupPublic("X7K2MP", "other@example.com"))
                .isInstanceOf(com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException.class);
    }

    private User user(Long id) {
        User u = new User();
        u.setId(id);
        u.setFullName("Nguyễn Văn An");
        u.setEmail("an.nguyen@example.com");
        u.setPhone("0901234567");
        u.setIsDeleted(false);
        return u;
    }

    private Flight openFlight(Long id, String number) {
        Airline airline = new Airline();
        airline.setId(1L);
        airline.setAirlineCode("VN");
        airline.setAirlineName("Vietnam Airlines");

        Aircraft aircraft = new Aircraft();
        aircraft.setId(3L);
        aircraft.setAircraftCode("VN-A321-05");
        aircraft.setModel("Airbus A321neo");

        City hanCity = new City();
        hanCity.setCityName("Hà Nội");
        Airport han = new Airport();
        han.setId(1L);
        han.setAirportCode("HAN");
        han.setAirportName("Nội Bài");
        han.setCity(hanCity);

        City dadCity = new City();
        dadCity.setCityName("Đà Nẵng");
        Airport dad = new Airport();
        dad.setId(3L);
        dad.setAirportCode("DAD");
        dad.setAirportName("Đà Nẵng");
        dad.setCity(dadCity);

        Flight f = new Flight();
        f.setId(id);
        f.setFlightNumber(number);
        f.setAirline(airline);
        f.setAircraft(aircraft);
        f.setDepartureAirport(han);
        f.setArrivalAirport(dad);
        f.setScheduledDeparture(LocalDateTime.now().plusDays(5));
        f.setScheduledArrival(LocalDateTime.now().plusDays(5).plusMinutes(85));
        f.setOperationStatus(FlightOperationStatus.SCHEDULED);
        f.setSalesStatus(SalesStatus.OPEN);
        f.setIsDeleted(false);
        return f;
    }

    private FareClass fareClass(Long id, Airline airline) {
        FareClass fc = new FareClass();
        fc.setId(id);
        fc.setAirline(airline);
        fc.setFareClassCode("VN_ECON_FLEX");
        fc.setFareClassName("Phổ thông linh hoạt");
        fc.setSeatClass(SeatClass.ECONOMY);
        fc.setIsActive(true);
        fc.setIsDeleted(false);
        return fc;
    }

    private FareRule fareRule(Long id, FareClass fc) {
        FareRule r = new FareRule();
        r.setId(id);
        r.setFareClass(fc);
        r.setVersion(1);
        r.setIsRefundable(true);
        r.setRefundMinHoursBeforeDeparture(24);
        r.setRefundPercent(new BigDecimal("90"));
        r.setDescription("Hoàn 90% trước 24h");
        return r;
    }
}
