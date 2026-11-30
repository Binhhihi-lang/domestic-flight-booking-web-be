package com.example.domesticflightbookingwebbackend.service.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Gửi mail qua SMTP (spring.mail.*) khi đặt {@code app.mail.provider=smtp}.
 *
 * <p>Thư gửi dạng multipart: bản HTML dựng từ {@link MailTemplates} kèm bản text
 * cho trình đọc mail không hỗ trợ HTML.
 *
 * <p>Khi chưa cấu hình SMTP ({@code app.mail.enabled=false} — mặc định ở
 * profile local), chỉ ghi log liên kết thay vì ném lỗi: luồng quên mật khẩu
 * vẫn chạy được khi dev không có mail server, và token KHÔNG bị lộ ra response.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "smtp")
public class SmtpMailService implements MailService {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    /** Logo nhúng kèm thư (CID) — hiển thị được cả khi domain chưa có file ảnh. */
    private static final String INLINE_LOGO_PATH = "mail/logo-vinafly.png";
    private static final String INLINE_LOGO_CID = "vf-logo";

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String fromAddress;
    private final String fromName;
    private final String appName;
    private final String logoUrl;
    private final ClassPathResource inlineLogo;
    private final String host;
    private final int port;

    public SmtpMailService(
            JavaMailSender mailSender,
            @Value("${app.mail.enabled:false}") boolean enabled,
            @Value("${app.mail.from:no-reply@vinafly.local}") String fromAddress,
            @Value("${app.mail.from-name:VinaFly}") String fromName,
            @Value("${app.name:VinaFly}") String appName,
            @Value("${app.mail.logo-url:}") String logoUrl,
            @Value("${spring.mail.host:}") String host,
            @Value("${spring.mail.port:25}") int port) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.fromAddress = fromAddress;
        this.fromName = (fromName == null || fromName.isBlank()) ? appName : fromName;
        this.appName = appName;
        this.logoUrl = logoUrl == null ? "" : logoUrl.trim();
        this.inlineLogo = new ClassPathResource(INLINE_LOGO_PATH);
        this.host = host;
        this.port = port;
    }

    @Override
    public void sendPasswordReset(MailMessage message) {
        if (!enabled) {
            log.warn("[mail TẮT] Không gửi thư. Đặt MAIL_ENABLED=true trong .env để bật. "
                            + "Liên kết đặt lại mật khẩu cho {}: {} (hết hạn {})",
                    message.to(), message.resetLink(), TIME_FORMAT.format(message.expiresAt()));
            return;
        }

        log.info("Bắt đầu gửi thư đặt lại mật khẩu: to={}, from={}, qua {}:{}",
                message.to(), fromAddress, host, port);

        String expiresFormatted = TIME_FORMAT.format(message.expiresAt());
        String subject = MailTemplates.passwordResetSubject(appName);
        String textPart = MailTemplates.passwordResetText(appName, message, expiresFormatted);
        String htmlPart = MailTemplates.passwordResetHtml(appName, logoSrc(), message, expiresFormatted);

        try {
            sendMultipart(message.to(), subject, textPart, htmlPart);
            log.info("Đã gửi thư đặt lại mật khẩu tới {}", message.to());
        } catch (MailException e) {
            // In cả cause để thấy lỗi SMTP gốc (sai app password, chặn cổng 587…)
            log.error("Gửi thư thất bại tới {} qua {}:{} — {}",
                    message.to(), host, port, e.getMostSpecificCause().getMessage(), e);
            throw e;
        }
    }

    @Override
    public void sendBookingConfirmation(
            String to,
            String customerName,
            String bookingCode,
            String totalAmountFormatted,
            List<String> ticketLines) {
        if (to == null || to.isBlank()) {
            return;
        }
        List<String> safeLines = (ticketLines == null) ? List.of() : ticketLines;
        String ticketBlock = safeLines.isEmpty() ? "(Đang cập nhật)" : String.join("\n", safeLines);
        if (!enabled) {
            log.info("[mail TẮT] Xác nhận đặt vé PNR={} tới {} ({}) — Tổng thanh toán: {} — Vé điện tử:\n{}",
                    bookingCode, to, customerName, totalAmountFormatted, ticketBlock);
            return;
        }

        String displayName = (customerName == null || customerName.isBlank()) ? "Quý khách" : customerName;
        String subject = MailTemplates.bookingSubject(appName, bookingCode);
        String textPart = MailTemplates.bookingText(appName, displayName, bookingCode, totalAmountFormatted, safeLines);
        String htmlPart = MailTemplates.bookingHtml(appName, logoSrc(), displayName, bookingCode, totalAmountFormatted, safeLines);

        try {
            sendMultipart(to, subject, textPart, htmlPart);
            log.info("Đã gửi email xác nhận vé điện tử PNR={} tới {}", bookingCode, to);
        } catch (MailException e) {
            log.warn("Không thể gửi email xác nhận vé điện tử PNR={} tới {}: {}",
                    bookingCode, to, e.getMessage());
        }
    }

    /** Ưu tiên logo nhúng kèm thư; không có file thì dùng URL cấu hình; không có nữa thì biểu tượng máy bay. */
    private String logoSrc() {
        return inlineLogo.exists() ? "cid:" + INLINE_LOGO_CID : logoUrl;
    }

    @Override
    public void sendEvent(MailEventMessage message) {
        if (message == null || message.to() == null || message.to().isBlank()) {
            return;
        }
        if (!enabled) {
            log.info("[mail TẮT] Không gửi thư sự kiện {} tới {}: {}",
                    message.kind(), message.to(), message.subject());
            return;
        }
        String textPart = MailTemplates.eventText(appName, message);
        String htmlPart = MailTemplates.eventHtml(appName, logoSrc(), message);
        try {
            sendMultipart(message.to(), message.subject(), textPart, htmlPart);
            log.info("Đã gửi thư sự kiện {} tới {}", message.kind(), message.to());
        } catch (MailException e) {
            log.warn("Không gửi được thư sự kiện {} tới {}: {}",
                    message.kind(), message.to(), e.getMessage());
        }
    }

    private void sendMultipart(String to, String subject, String textPart, String htmlPart) {
        MimeMessage mime = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper =
                    new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(textPart, htmlPart);
            if (inlineLogo.exists()) {
                helper.addInline(INLINE_LOGO_CID, inlineLogo, "image/png");
            }
        } catch (MessagingException | java.io.UnsupportedEncodingException e) {
            throw new MailPreparationException("Không dựng được thư gửi tới " + to, e);
        }
        mailSender.send(mime);
    }
}
