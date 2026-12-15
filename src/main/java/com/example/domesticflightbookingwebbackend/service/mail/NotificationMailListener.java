package com.example.domesticflightbookingwebbackend.service.mail;

import com.example.domesticflightbookingwebbackend.entity.NotificationType;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.service.notification.NotificationCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Gửi email cho các sự kiện nghiệp vụ dựa trên thông báo in-app vừa tạo.
 *
 * <p>Một điểm móc duy nhất: {@code NotificationService.notify()} phát
 * {@link NotificationCreatedEvent}; listener chạy sau khi transaction commit
 * (rollback thì không gửi) và bất đồng bộ để không chặn request.
 *
 * <p>Chỉ gửi cho CUSTOMER — cảnh báo nội bộ của STAFF/ADMIN ở lại In-app.
 * Bật/tắt từng sự kiện bằng {@code MAIL_EVENTS}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationMailListener {

    /** Các loại đã có mẫu thư; loại khác chỉ hiện In-app. */
    private static final Set<NotificationType> SUPPORTED = EnumSet.of(
            NotificationType.BOOKING_CANCELLED,
            NotificationType.FLIGHT_CANCELLED,
            NotificationType.FLIGHT_SCHEDULE_CHANGED,
            NotificationType.FLIGHT_DELAYED,
            NotificationType.VOUCHER_ASSIGNED,
            NotificationType.VOUCHER_EXPIRING);

    private final MailService mailService;
    private final UserRepository userRepository;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.events:}")
    private String configuredEvents;

    @Value("${app.web.base-url:http://localhost:4200}")
    private String webBaseUrl;

    @Value("${app.name:VinaFly}")
    private String appName;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        try {
            handle(event);
        } catch (RuntimeException e) {
            // Gửi mail lỗi không được ảnh hưởng nghiệp vụ đã hoàn tất.
            log.warn("Không gửi được email cho thông báo {}: {}",
                    event == null ? null : event.type(), e.getMessage(), e);
        }
    }

    private void handle(NotificationCreatedEvent event) {
        if (!mailEnabled || event == null || event.type() == null || event.userId() == null) {
            return;
        }
        if (!SUPPORTED.contains(event.type()) || !isEventEnabled(event.type())) {
            return;
        }

        User user = userRepository.findWithRoleById(event.userId()).orElse(null);
        if (user == null || Boolean.TRUE.equals(user.getIsDeleted())
                || !Boolean.TRUE.equals(user.getIsActive())) {
            return;
        }
        String role = user.getPrimaryRoleName() == null ? "" : user.getPrimaryRoleName();
        if (!user.hasRole("CUSTOMER")) {
            log.debug("Bỏ gửi email {} cho userId={} vì vai trò {}",
                    event.type(), user.getId(), role);
            return;
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            return;
        }

        mailService.sendEvent(toMessage(event, user));
    }

    private MailEventMessage toMessage(NotificationCreatedEvent event, User user) {
        MailEventMessage.Kind kind = switch (event.type()) {
            case FLIGHT_CANCELLED, FLIGHT_SCHEDULE_CHANGED, FLIGHT_DELAYED -> MailEventMessage.Kind.FLIGHT;
            case VOUCHER_ASSIGNED, VOUCHER_EXPIRING -> MailEventMessage.Kind.VOUCHER;
            default -> MailEventMessage.Kind.BOOKING;
        };
        String ctaLabel = switch (event.type()) {
            case BOOKING_CANCELLED -> "Xem đơn đặt vé";
            case FLIGHT_CANCELLED, FLIGHT_SCHEDULE_CHANGED, FLIGHT_DELAYED -> "Xem chuyến bay";
            case VOUCHER_ASSIGNED, VOUCHER_EXPIRING -> "Xem ví voucher";
            default -> "Xem chi tiết";
        };
        return new MailEventMessage(
                user.getEmail(),
                user.getFullName(),
                "[" + appName + "] " + event.title(),
                event.title(),
                event.body(),
                ctaLabel,
                absoluteUrl(event.linkUrl()),
                kind);
    }

    /** link_url trong DB là đường dẫn nội bộ; email cần URL tuyệt đối mới bấm được. */
    private String absoluteUrl(String linkUrl) {
        if (linkUrl == null || linkUrl.isBlank()) {
            return "";
        }
        if (linkUrl.startsWith("http://") || linkUrl.startsWith("https://")) {
            return linkUrl;
        }
        String base = webBaseUrl == null ? "" : webBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + (linkUrl.startsWith("/") ? linkUrl : "/" + linkUrl);
    }

    private boolean isEventEnabled(NotificationType type) {
        if (configuredEvents == null || configuredEvents.isBlank()) {
            return false;
        }
        String target = type.name().toUpperCase(Locale.ROOT);
        for (String token : configuredEvents.split(",")) {
            if (token.trim().toUpperCase(Locale.ROOT).equals(target)) {
                return true;
            }
        }
        return false;
    }
}
