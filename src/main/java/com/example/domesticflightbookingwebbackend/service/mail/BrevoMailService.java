package com.example.domesticflightbookingwebbackend.service.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gửi email giao dịch qua Brevo (Sendinblue) Transactional Email API v3 (HTTPS cổng 443).
 *
 * <p>Endpoint: {@code POST https://api.brevo.com/v3/smtp/email} với header {@code api-key}.
 * Miễn phí 300 email/ngày, hỗ trợ đăng ký bằng Gmail cá nhân và gửi ngay lập tức trên VPS/Cloud
 * mà không bị chặn cổng SMTP (25/465/587).
 *
 * <p>Phục vụ 2 sự kiện giao dịch trọng yếu theo tài liệu thiết kế:
 * <ol>
 *   <li>{@code AUTH-04}: Khôi phục / đặt lại mật khẩu ({@link #sendPasswordReset(MailMessage)})</li>
 *   <li>{@code FR-TKT-01 / PAY-01}: Xác nhận đặt chỗ &amp; phát hành vé điện tử
 *       ({@link #sendBookingConfirmation(String, String, String, String, List)})</li>
 * </ol>
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "brevo", matchIfMissing = true)
public class BrevoMailService implements MailService {

    static final String DEFAULT_BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final RestClient restClient;
    private final boolean enabled;
    private final String fromAddress;
    private final String fromName;
    private final String appName;
    private final String apiKey;
    private final String apiUrl;
    private final String logoUrl;

    @Autowired
    public BrevoMailService(
            @Value("${app.mail.enabled:false}") boolean enabled,
            @Value("${app.mail.from:no-reply@vinafly.local}") String fromAddress,
            @Value("${app.mail.from-name:VinaFly}") String fromName,
            @Value("${app.name:VinaFly}") String appName,
            @Value("${app.mail.brevo.api-key:}") String apiKey,
            @Value("${app.mail.brevo.url:" + DEFAULT_BREVO_URL + "}") String apiUrl,
            @Value("${app.mail.logo-url:}") String logoUrl) {
        this(RestClient.create(), enabled, fromAddress, fromName, appName, apiKey, apiUrl, logoUrl);
    }

    BrevoMailService(
            RestClient restClient,
            boolean enabled,
            String fromAddress,
            String fromName,
            String appName,
            String apiKey,
            String apiUrl,
            String logoUrl) {
        this.restClient = restClient;
        this.enabled = enabled;
        this.fromAddress = fromAddress;
        this.fromName = (fromName == null || fromName.isBlank()) ? appName : fromName;
        this.appName = appName;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiUrl = (apiUrl == null || apiUrl.isBlank()) ? DEFAULT_BREVO_URL : apiUrl.trim();
        this.logoUrl = logoUrl == null ? "" : logoUrl.trim();
    }

    public boolean isConfigured() {
        return enabled && !apiKey.isBlank();
    }

    @Override
    public void sendPasswordReset(MailMessage message) {
        if (message == null || message.to() == null || message.to().isBlank()) {
            return;
        }
        String expiresFormatted = TIME_FORMAT.format(message.expiresAt());
        if (!isConfigured()) {
            log.warn("[brevo TẮT/CHƯA CÓ BREVO_API_KEY] Không gửi thư. Đặt MAIL_ENABLED=true và điền BREVO_API_KEY. "
                            + "Liên kết đặt lại mật khẩu cho {}: {} (hết hạn {})",
                    message.to(), message.resetLink(), expiresFormatted);
            return;
        }

        String subject = MailTemplates.passwordResetSubject(appName);
        String textContent = MailTemplates.passwordResetText(appName, message, expiresFormatted);
        String htmlContent = MailTemplates.passwordResetHtml(appName, logoUrl, message, expiresFormatted);

        log.info("Bắt đầu gửi thư đặt lại mật khẩu qua Brevo: to={}, from={}", message.to(), fromAddress);
        try {
            sendViaBrevo(message.to(), message.fullName(), subject, textContent, htmlContent);
            log.info("Đã gửi thư đặt lại mật khẩu qua Brevo tới {}", message.to());
        } catch (RestClientResponseException e) {
            log.error("Brevo trả lỗi HTTP {} khi gửi thư đặt lại mật khẩu tới {}: {}",
                    e.getStatusCode().value(), message.to(), e.getResponseBodyAsString(), e);
            throw e;
        } catch (RestClientException e) {
            log.error("Không thể kết nối Brevo khi gửi thư đặt lại mật khẩu tới {}: {}",
                    message.to(), e.getMessage(), e);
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

        if (!isConfigured()) {
            log.info("[brevo TẮT/CHƯA CÓ BREVO_API_KEY] Xác nhận đặt vé PNR={} tới {} ({}) — Tổng thanh toán: {} — Vé điện tử:\n{}",
                    bookingCode, to, customerName, totalAmountFormatted, ticketBlock);
            return;
        }

        String displayName = (customerName == null || customerName.isBlank()) ? "Quý khách" : customerName;
        String subject = MailTemplates.bookingSubject(appName, bookingCode);
        String textContent = MailTemplates.bookingText(appName, displayName, bookingCode, totalAmountFormatted, safeLines);
        String htmlContent = MailTemplates.bookingHtml(appName, logoUrl, displayName, bookingCode, totalAmountFormatted, safeLines);

        try {
            sendViaBrevo(to, displayName, subject, textContent, htmlContent);
            log.info("Đã gửi email xác nhận vé điện tử qua Brevo: PNR={} tới {}", bookingCode, to);
        } catch (RestClientResponseException e) {
            log.warn("Brevo trả lỗi HTTP {} khi gửi email xác nhận vé điện tử PNR={} tới {}: {}",
                    e.getStatusCode().value(), bookingCode, to, e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.warn("Không thể gửi email xác nhận vé điện tử qua Brevo PNR={} tới {}: {}",
                    bookingCode, to, e.getMessage());
        }
    }

    @Override
    public void sendEvent(MailEventMessage message) {
        if (message == null || message.to() == null || message.to().isBlank()) {
            return;
        }
        if (!isConfigured()) {
            log.info("[brevo TẮT/CHƯA CÓ BREVO_API_KEY] Không gửi thư sự kiện {} tới {}: {}",
                    message.kind(), message.to(), message.subject());
            return;
        }
        String textContent = MailTemplates.eventText(appName, message);
        String htmlContent = MailTemplates.eventHtml(appName, logoUrl, message);
        try {
            sendViaBrevo(message.to(), message.fullName(), message.subject(), textContent, htmlContent);
            log.info("Đã gửi thư sự kiện {} qua Brevo tới {}", message.kind(), message.to());
        } catch (RestClientResponseException e) {
            log.warn("Brevo trả lỗi HTTP {} khi gửi thư sự kiện {} tới {}: {}",
                    e.getStatusCode().value(), message.kind(), message.to(), e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.warn("Không gửi được thư sự kiện {} qua Brevo tới {}: {}",
                    message.kind(), message.to(), e.getMessage());
        }
    }

    private void sendViaBrevo(
            String toEmail,
            String toName,
            String subject,
            String textContent,
            String htmlContent) {
        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("email", fromAddress);
        sender.put("name", fromName);

        Map<String, Object> recipient = new LinkedHashMap<>();
        recipient.put("email", toEmail);
        if (toName != null && !toName.isBlank()) {
            recipient.put("name", toName);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", sender);
        payload.put("to", List.of(recipient));
        payload.put("subject", subject);
        payload.put("textContent", textContent);
        payload.put("htmlContent", htmlContent);

        restClient.post()
                .uri(apiUrl)
                .header("api-key", apiKey)
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }
}
