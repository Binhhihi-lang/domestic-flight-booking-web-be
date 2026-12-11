package com.example.domesticflightbookingwebbackend.service.mail;

import com.example.domesticflightbookingwebbackend.entity.NotificationType;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.service.notification.NotificationCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("NotificationMailListener — Lắng nghe sự kiện thông báo để gửi email đúng đối tượng và allowlist")
class NotificationMailListenerTest {

    private static final String EVENTS =
            "BOOKING_CANCELLED,FLIGHT_CANCELLED,FLIGHT_SCHEDULE_CHANGED,FLIGHT_DELAYED,"
                    + "VOUCHER_ASSIGNED,VOUCHER_EXPIRING";

    private MailService mailService;
    private UserRepository userRepository;
    private NotificationMailListener listener;

    @BeforeEach
    void setUp() {
        mailService = mock(MailService.class);
        userRepository = mock(UserRepository.class);
        listener = new NotificationMailListener(mailService, userRepository);
        ReflectionTestUtils.setField(listener, "mailEnabled", true);
        ReflectionTestUtils.setField(listener, "configuredEvents", EVENTS);
        ReflectionTestUtils.setField(listener, "webBaseUrl", "http://103.74.100.134/");
        ReflectionTestUtils.setField(listener, "appName", "VinaFly");
    }

    @Test
    @DisplayName("onNotificationCreated: gửi email kèm link tuyệt đối cho khách hàng khi sự kiện nằm trong cấu hình")
    void onNotificationCreated_khachHangVaSuKienDuocBat_guiMailVoiLinkTuyetDoi() {
        when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user(7L, "CUSTOMER")));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_CANCELLED,
                "Đơn đặt vé DH-1049 đã huỷ", "Đơn đã huỷ theo yêu cầu.",
                "/account/bookings/12"));

        org.mockito.ArgumentCaptor<MailEventMessage> captor =
                org.mockito.ArgumentCaptor.forClass(MailEventMessage.class);
        verify(mailService).sendEvent(captor.capture());

        MailEventMessage mail = captor.getValue();
        assertThat(mail.to()).isEqualTo("khach@vinafly.vn");
        assertThat(mail.subject()).isEqualTo("[VinaFly] Đơn đặt vé DH-1049 đã huỷ");
        assertThat(mail.ctaUrl()).isEqualTo("http://103.74.100.134/account/bookings/12");
        assertThat(mail.kind()).isEqualTo(MailEventMessage.Kind.BOOKING);
    }

    @Test
    @DisplayName("onNotificationCreated: sự kiện chuyến bay gắn loại FLIGHT và nút Xem chuyến bay")
    void onNotificationCreated_suKienChuyenBay_dungNhomMauFlight() {
        when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user(7L, "CUSTOMER")));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.FLIGHT_CANCELLED,
                "Chuyến QH 204 đã huỷ", "Chuyến bay đã bị huỷ.",
                "/account/bookings/12"));

        org.mockito.ArgumentCaptor<MailEventMessage> captor =
                org.mockito.ArgumentCaptor.forClass(MailEventMessage.class);
        verify(mailService).sendEvent(captor.capture());
        assertThat(captor.getValue().kind()).isEqualTo(MailEventMessage.Kind.FLIGHT);
        assertThat(captor.getValue().ctaLabel()).isEqualTo("Xem chuyến bay");
    }

    @Test
    @DisplayName("onNotificationCreated: không gửi email thông báo sự kiện sang tài khoản STAFF hoặc ADMIN")
    void onNotificationCreated_taiKhoanStaffHoacAdmin_khongGuiMail() {
        when(userRepository.findWithRoleById(9L)).thenReturn(Optional.of(user(9L, "STAFF")));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                9L, NotificationType.BOOKING_CANCELLED,
                "Đơn đã huỷ", "Nội bộ", "/admin/bookings/1"));

        verify(mailService, never()).sendEvent(any());
    }

    @Test
    @DisplayName("onNotificationCreated: bỏ qua sự kiện không nằm trong danh sách allowlist configuredEvents")
    void onNotificationCreated_suKienNgoaiAllowlist_khongGuiMail() {
        ReflectionTestUtils.setField(listener, "configuredEvents", "BOOKING_CANCELLED");
        when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user(7L, "CUSTOMER")));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.FLIGHT_DELAYED, "Trễ chuyến", "Trễ 30 phút", "/x"));

        verifyNoInteractions(mailService);
    }

    @Test
    @DisplayName("onNotificationCreated: không gửi email cho các sự kiện chỉ hiển thị in-app")
    void onNotificationCreated_suKienChiInApp_khongGuiMail() {
        // BOOKING_PAYMENT_EXPIRING và BOOKING_EXPIRED cố ý không nằm trong SUPPORTED.
        ReflectionTestUtils.setField(listener, "configuredEvents",
                EVENTS + ",BOOKING_EXPIRED,BOOKING_PAYMENT_EXPIRING,BOOKING_CONFIRMED");
        when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user(7L, "CUSTOMER")));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_EXPIRED, "Hết hạn", "...", "/x"));
        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_PAYMENT_EXPIRING, "Sắp hết hạn", "...", "/x"));
        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_CONFIRMED, "Đã thanh toán", "...", "/x"));

        verify(mailService, never()).sendEvent(any());
    }

    @Test
    @DisplayName("onNotificationCreated: bỏ qua gửi email khi cờ mailEnabled đang tắt")
    void onNotificationCreated_coMailTat_khongGuiMail() {
        ReflectionTestUtils.setField(listener, "mailEnabled", false);
        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_CANCELLED, "Huỷ", "...", "/x"));

        verifyNoInteractions(mailService);
    }

    @Test
    @DisplayName("onNotificationCreated: không gửi email cho tài khoản người dùng đã bị xóa mềm")
    void onNotificationCreated_userDaXoaMem_khongGuiMail() {
        User deleted = user(7L, "CUSTOMER");
        deleted.setIsDeleted(true);
        when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(deleted));

        listener.onNotificationCreated(new NotificationCreatedEvent(
                7L, NotificationType.BOOKING_CANCELLED, "Huỷ", "...", "/x"));

        verify(mailService, never()).sendEvent(any());
    }

    private static User user(Long id, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User u = new User();
        u.setId(id);
        u.setEmail("khach@vinafly.vn");
        u.setFullName("Chu Tiến Bình");
        u.getRoles().add(role);
        u.setIsActive(true);
        u.setIsDeleted(false);
        return u;
    }
}
