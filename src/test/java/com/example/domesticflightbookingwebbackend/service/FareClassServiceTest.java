package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.masterdata.FareClassRequest;
import com.example.domesticflightbookingwebbackend.dto.response.masterdata.FareClassResponse;
import com.example.domesticflightbookingwebbackend.entity.Airline;
import com.example.domesticflightbookingwebbackend.entity.FareClass;
import com.example.domesticflightbookingwebbackend.entity.SeatClass;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.mapper.FareClassMapper;
import com.example.domesticflightbookingwebbackend.repository.AirlineRepository;
import com.example.domesticflightbookingwebbackend.repository.FareClassRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightFareRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("FareClassService — Quản lý danh mục hạng vé theo hãng hàng không")
class FareClassServiceTest {

    private FareClassRepository fareClassRepository;
    private AirlineRepository airlineRepository;
    private FlightFareRepository flightFareRepository;
    private FareClassService service;

    @BeforeEach
    void setUp() {
        fareClassRepository = mock(FareClassRepository.class);
        airlineRepository = mock(AirlineRepository.class);
        flightFareRepository = mock(FlightFareRepository.class);
        service = new FareClassService(
                fareClassRepository, airlineRepository, flightFareRepository, new FareClassMapper());
    }

    @Test
    @DisplayName("create: tự động gắn tiền tố mã hãng (ví dụ VN_) khi tạo hạng vé mới")
    void create_chuaCoTienToHang_tuDongGanTienToInHoa() {
        Airline vn = airline(1L, "VN", "Vietnam Airlines");
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(vn));
        when(fareClassRepository.existsByFareClassCodeAndIsDeletedFalse("VN_ECON_SAVER")).thenReturn(false);
        when(fareClassRepository.save(any(FareClass.class))).thenAnswer(inv -> {
            FareClass fc = inv.getArgument(0);
            fc.setId(10L);
            return fc;
        });

        FareClassResponse res = service.create(new FareClassRequest(
                1L, "econ_saver", "Phổ thông tiết kiệm", "ECONOMY", "ACTIVE"));

        assertThat(res.fareClassCode()).isEqualTo("VN_ECON_SAVER");
        assertThat(res.airlineCode()).isEqualTo("VN");
        assertThat(res.status()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("create: không nhân đôi tiền tố hãng nếu mã hạng vé đã bắt đầu bằng mã hãng")
    void create_daCoTienToHang_khongNhanDoiTienTo() {
        Airline vj = airline(2L, "VJ", "VietJet Air");
        when(airlineRepository.findById(2L)).thenReturn(Optional.of(vj));
        when(fareClassRepository.existsByFareClassCodeAndIsDeletedFalse("VJ_BIZ_FLEX")).thenReturn(false);
        when(fareClassRepository.save(any(FareClass.class))).thenAnswer(inv -> inv.getArgument(0));

        FareClassResponse res = service.create(new FareClassRequest(
                2L, "VJ_BIZ_FLEX", "Thương gia linh hoạt", "BUSINESS", "ACTIVE"));

        assertThat(res.fareClassCode()).isEqualTo("VJ_BIZ_FLEX");
    }

    @Test
    @DisplayName("create: ném DuplicateResourceException (1005) khi trùng mã hạng vé")
    void create_trungMaHangVe_nem1005() {
        when(airlineRepository.findById(1L)).thenReturn(Optional.of(airline(1L, "VN", "Vietnam Airlines")));
        when(fareClassRepository.existsByFareClassCodeAndIsDeletedFalse("VN_ECON_SAVER")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new FareClassRequest(
                1L, "ECON_SAVER", "Phổ thông", "ECONOMY", "ACTIVE")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("create: ném ResourceNotFoundException (1004) khi hãng bay không tồn tại")
    void create_hangBayKhongTonTai_nem1004() {
        when(airlineRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new FareClassRequest(
                99L, "ECON_SAVER", "Phổ thông", "ECONOMY", "ACTIVE")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("update: cập nhật tên và phân hạng ghế nhưng giữ nguyên hãng và mã hạng vé")
    void update_duLieuMoi_giuNguyenMaVaHangBay() {
        Airline vn = airline(1L, "VN", "Vietnam Airlines");
        FareClass existing = new FareClass();
        existing.setId(5L);
        existing.setAirline(vn);
        existing.setFareClassCode("VN_ECON_SAVER");
        existing.setFareClassName("Cũ");
        existing.setSeatClass(SeatClass.ECONOMY);

        when(fareClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(fareClassRepository.save(any(FareClass.class))).thenAnswer(inv -> inv.getArgument(0));

        FareClassResponse res = service.update(5L, new FareClassRequest(
                2L, "OTHER_CODE", "Tên mới", "PREMIUM_ECONOMY", "INACTIVE"));

        assertThat(res.airlineId()).isEqualTo(1L);
        assertThat(res.fareClassCode()).isEqualTo("VN_ECON_SAVER");
        assertThat(res.fareClassName()).isEqualTo("Tên mới");
        assertThat(res.seatClass()).isEqualTo("PREMIUM_ECONOMY");
        assertThat(res.status()).isEqualTo("INACTIVE");
    }

    @Test
    @DisplayName("delete: chặn xóa hạng vé đang được gán giá chuyến bay (1006)")
    void delete_dangCoGiaChuyenBay_nem1006() {
        FareClass existing = new FareClass();
        existing.setId(5L);
        when(fareClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(flightFareRepository.existsByFareClassId(5L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(5L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("delete: xóa mềm hạng vé thành công khi chưa có chuyến bay sử dụng")
    void delete_chuaSuDung_xoaMemThanhCong() {
        FareClass existing = new FareClass();
        existing.setId(5L);
        when(fareClassRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(flightFareRepository.existsByFareClassId(5L)).thenReturn(false);

        service.delete(5L);

        assertThat(existing.getIsDeleted()).isTrue();
        assertThat(existing.getIsActive()).isFalse();
        verify(fareClassRepository).save(existing);
    }

    private Airline airline(Long id, String code, String name) {
        Airline a = new Airline();
        a.setId(id);
        a.setAirlineCode(code);
        a.setAirlineName(name);
        a.setIsDeleted(false);
        return a;
    }
}
