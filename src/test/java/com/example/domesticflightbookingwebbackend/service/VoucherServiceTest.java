package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.voucher.VoucherRequest;
import com.example.domesticflightbookingwebbackend.dto.response.voucher.VoucherResponse;
import com.example.domesticflightbookingwebbackend.entity.DiscountType;
import com.example.domesticflightbookingwebbackend.entity.NotificationType;
import com.example.domesticflightbookingwebbackend.entity.TripTypeCondition;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.entity.UserVoucher;
import com.example.domesticflightbookingwebbackend.entity.UserVoucherSource;
import com.example.domesticflightbookingwebbackend.entity.UserVoucherStatus;
import com.example.domesticflightbookingwebbackend.entity.Voucher;
import com.example.domesticflightbookingwebbackend.entity.VoucherDistributionType;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.repository.AirlineRepository;
import com.example.domesticflightbookingwebbackend.repository.AirportRepository;
import com.example.domesticflightbookingwebbackend.repository.FareClassRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.repository.UserVoucherRepository;
import com.example.domesticflightbookingwebbackend.repository.VoucherExcludedFlightRepository;
import com.example.domesticflightbookingwebbackend.repository.VoucherRepository;
import com.example.domesticflightbookingwebbackend.repository.VoucherScopeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit test nghiệp vụ tạo, nhận (claim) và tặng (assign) voucher. */
@DisplayName("VoucherService — Tạo, nhận và tặng voucher ưu đãi")
class VoucherServiceTest {

    private VoucherRepository voucherRepository;
    private VoucherScopeRepository scopeRepository;
    private VoucherExcludedFlightRepository excludedRepository;
    private UserVoucherRepository userVoucherRepository;
    private UserRepository userRepository;
    private NotificationService notificationService;
    private VoucherService service;

    @BeforeEach
    void setUp() {
        voucherRepository = mock(VoucherRepository.class);
        scopeRepository = mock(VoucherScopeRepository.class);
        excludedRepository = mock(VoucherExcludedFlightRepository.class);
        userVoucherRepository = mock(UserVoucherRepository.class);
        userRepository = mock(UserRepository.class);
        notificationService = mock(NotificationService.class);

        service = new VoucherService(
                voucherRepository,
                scopeRepository,
                excludedRepository,
                userVoucherRepository,
                userRepository,
                mock(AirlineRepository.class),
                mock(FareClassRepository.class),
                mock(FlightRepository.class),
                mock(AirportRepository.class));
        service.setNotificationService(notificationService);
    }

    @Test
    @DisplayName("create: chuẩn hóa mã voucher in hoa, bỏ khoảng trắng và lưu thành công")
    void create_duLieuHopLe_chuanHoaMaInHoaVaLuuThanhCong() {
        // Arrange
        VoucherRequest req = sampleRequest("  summer26 ", "PERCENT", BigDecimal.valueOf(15),
                LocalDate.now(), LocalDate.now().plusDays(10));
        when(voucherRepository.existsByVoucherCodeAndIsDeletedFalse("SUMMER26")).thenReturn(false);
        when(voucherRepository.save(any(Voucher.class))).thenAnswer(inv -> {
            Voucher saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        // Act
        VoucherResponse response = service.create(req);

        // Assert
        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.voucherCode()).isEqualTo("SUMMER26");
        assertThat(response.status()).isEqualTo("ACTIVE");
        verify(voucherRepository).save(any(Voucher.class));
    }

    @Test
    @DisplayName("create: ném DuplicateResourceException khi trùng mã voucher và không gọi save")
    void create_trungMaVoucher_nemDuplicateVaKhongLuu() {
        // Arrange
        VoucherRequest req = sampleRequest("TET2026", "AMOUNT", BigDecimal.valueOf(50_000),
                LocalDate.now(), LocalDate.now().plusDays(5));
        when(voucherRepository.existsByVoucherCodeAndIsDeletedFalse("TET2026")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(DuplicateResourceException.class);
        verify(voucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("create: từ chối lưu khi ngày kết thúc nhỏ hơn ngày bắt đầu")
    void create_ngayKetThucTruocNgayBatDau_nemBusinessExceptionVaKhongLuu() {
        // Arrange
        LocalDate today = LocalDate.now();
        VoucherRequest req = sampleRequest("BADDATE", "AMOUNT", BigDecimal.valueOf(50_000),
                today, today.minusDays(1));
        when(voucherRepository.existsByVoucherCodeAndIsDeletedFalse("BADDATE")).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Ngày kết thúc");
        verify(voucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("create: từ chối lưu khi phần trăm giảm vượt quá 100%")
    void create_phanTramVuot100_nemBusinessExceptionVaKhongLuu() {
        // Arrange
        VoucherRequest req = sampleRequest("BADPCT", "PERCENT", BigDecimal.valueOf(120),
                LocalDate.now(), LocalDate.now().plusDays(5));
        when(voucherRepository.existsByVoucherCodeAndIsDeletedFalse("BADPCT")).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("100");
        verify(voucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("claim: nhận voucher GLOBAL hợp lệ sẽ tăng lượt nhận và thêm vào ví khách")
    void claim_voucherGlobalHopLe_tangLuotVaLuuUserVoucher() {
        // Arrange
        Voucher voucher = activeVoucher(1L, VoucherDistributionType.GLOBAL);
        User user = user(20L);
        when(voucherRepository.findById(1L)).thenReturn(Optional.of(voucher));
        when(userVoucherRepository.existsByUserIdAndVoucherId(20L, 1L)).thenReturn(false);
        when(voucherRepository.incrementClaimedCount(1L)).thenReturn(1);
        when(userRepository.findById(20L)).thenReturn(Optional.of(user));
        when(userVoucherRepository.save(any(UserVoucher.class))).thenAnswer(inv -> {
            UserVoucher uv = inv.getArgument(0);
            uv.setId(99L);
            return uv;
        });

        // Act
        UserVoucher result = service.claim(1L, 20L);

        // Assert
        assertThat(result.getId()).isEqualTo(99L);
        assertThat(result.getStatus()).isEqualTo(UserVoucherStatus.AVAILABLE);
        assertThat(result.getSource()).isEqualTo(UserVoucherSource.CLAIMED);
        verify(voucherRepository).incrementClaimedCount(1L);
        verify(userVoucherRepository).save(any(UserVoucher.class));
    }

    @Test
    @DisplayName("claim: chặn nhận voucher loại ASSIGNED và không tăng lượt nhận")
    void claim_voucherLoaiAssigned_nemBusinessExceptionVaKhongTangLuot() {
        // Arrange
        Voucher voucher = activeVoucher(2L, VoucherDistributionType.ASSIGNED);
        when(voucherRepository.findById(2L)).thenReturn(Optional.of(voucher));

        // Act & Assert
        assertThatThrownBy(() -> service.claim(2L, 20L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("GLOBAL");
        verify(voucherRepository, never()).incrementClaimedCount(any());
        verify(userVoucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("claim: báo trùng khi khách hàng đã nhận voucher này trước đó")
    void claim_daNhanTruocDo_nemDuplicateVaKhongTangLuot() {
        // Arrange
        Voucher voucher = activeVoucher(3L, VoucherDistributionType.GLOBAL);
        when(voucherRepository.findById(3L)).thenReturn(Optional.of(voucher));
        when(userVoucherRepository.existsByUserIdAndVoucherId(20L, 3L)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> service.claim(3L, 20L))
                .isInstanceOf(DuplicateResourceException.class);
        verify(voucherRepository, never()).incrementClaimedCount(any());
        verify(userVoucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("claim: báo hết lượt và không lưu vào ví khi update có điều kiện trả về 0")
    void claim_hetLuotNhan_nemBusinessExceptionVaKhongLuuUserVoucher() {
        // Arrange
        Voucher voucher = activeVoucher(4L, VoucherDistributionType.GLOBAL);
        when(voucherRepository.findById(4L)).thenReturn(Optional.of(voucher));
        when(userVoucherRepository.existsByUserIdAndVoucherId(20L, 4L)).thenReturn(false);
        when(voucherRepository.incrementClaimedCount(4L)).thenReturn(0);

        // Act & Assert
        assertThatThrownBy(() -> service.claim(4L, 20L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hết lượt");
        verify(userVoucherRepository, never()).save(any());
    }

    @Test
    @DisplayName("assign: bỏ qua khách hàng đã sở hữu voucher và gửi thông báo cho người mới nhận")
    void assign_nhieuNguoiDung_boQuaNguoiDaCoVaGuiThongBaoNguoiMoi() {
        // Arrange
        Voucher voucher = activeVoucher(5L, VoucherDistributionType.ASSIGNED);
        User targetUser = user(31L);
        when(voucherRepository.findById(5L)).thenReturn(Optional.of(voucher));
        when(userVoucherRepository.existsByUserIdAndVoucherId(30L, 5L)).thenReturn(true);
        when(userVoucherRepository.existsByUserIdAndVoucherId(31L, 5L)).thenReturn(false);
        when(userRepository.findById(31L)).thenReturn(Optional.of(targetUser));
        when(userVoucherRepository.save(any(UserVoucher.class))).thenAnswer(inv -> {
            UserVoucher uv = inv.getArgument(0);
            uv.setId(77L);
            return uv;
        });

        // Act
        int assignedCount = service.assign(5L, List.of(30L, 31L));

        // Assert
        assertThat(assignedCount).isEqualTo(1);
        verify(userVoucherRepository).save(any(UserVoucher.class));
        verify(notificationService).notify(
                eq(31L),
                eq(NotificationType.VOUCHER_ASSIGNED),
                contains(voucher.getVoucherName()),
                any(),
                eq("/account/vouchers/77"),
                eq("voucher_assigned:77"));
    }

    private VoucherRequest sampleRequest(String code, String discountType, BigDecimal value,
                                         LocalDate start, LocalDate end) {
        return new VoucherRequest(
                code,
                "Ưu đãi bay nội địa",
                "Giảm giá vé",
                "GLOBAL",
                discountType,
                value,
                BigDecimal.valueOf(200_000),
                BigDecimal.valueOf(500_000),
                "ANY",
                start,
                end,
                100,
                true,
                null,
                null);
    }

    private Voucher activeVoucher(Long id, VoucherDistributionType distributionType) {
        Voucher v = new Voucher();
        v.setId(id);
        v.setVoucherCode("VOUCHER" + id);
        v.setVoucherName("Voucher #" + id);
        v.setDistributionType(distributionType);
        v.setDiscountType(DiscountType.AMOUNT);
        v.setDiscountValue(BigDecimal.valueOf(50_000));
        v.setApplicableTripType(TripTypeCondition.ANY);
        v.setStartDate(LocalDate.now().minusDays(1));
        v.setEndDate(LocalDate.now().plusDays(7));
        v.setClaimLimit(50);
        v.setClaimedCount(0);
        v.setIsActive(true);
        v.setIsDeleted(false);
        return v;
    }

    private User user(Long id) {
        User u = new User();
        u.setId(id);
        u.setEmail("user" + id + "@vinafly.vn");
        u.setFullName("Khách " + id);
        return u;
    }
}
