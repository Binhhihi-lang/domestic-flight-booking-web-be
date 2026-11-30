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

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gửi email giao dịch qua Mailjet Send API v3.1 (HTTPS cổng 443).
 *
 * <p>Khắc phục triệt để tình trạng VPS/Cloud chặn cổng SMTP (25/465/587).
 * Phục vụ 2 sự kiện giao dịch trọng yếu theo tài liệu thiết kế:
 * <ol>
 *   <li>{@code AUTH-04}: Khôi phục / đặt lại mật khẩu ({@link #sendPasswordReset(MailMessage)})</li>
 *   <li>{@code FR-TKT-01 / PAY-01}: Xác nhận đặt chỗ &amp; phát hành vé điện tử
 *       ({@link #sendBookingConfirmation(String, String, String, String, List)})</li>
 * </ol>
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "mailjet")
public class MailjetMailService implements MailService {

    static final String DEFAULT_MAILJET_URL = "https://api.mailjet.com/v3.1/send";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final RestClient restClient;
    private final boolean enabled;
    private final String fromAddress;
    private final String fromName;
    private final String appName;
    private final String apiKey;
    private final String apiSecret;
    private final String apiUrl;
    private final String logoUrl;

    @Autowired
    public MailjetMailService(
            @Value("${app.mail.enabled:false}") boolean enabled,
            @Value("${app.mail.from:no-reply@vinafly.local}") String fromAddress,
            @Value("${app.mail.from-name:VinaFly}") String fromName,
            @Value("${app.name:VinaFly}") String appName,
            @Value("${app.mail.mailjet.api-key:}") String apiKey,
            @Value("${app.mail.mailjet.api-secret:}") String apiSecret,
            @Value("${app.mail.mailjet.url:" + DEFAULT_MAILJET_URL + "}") String apiUrl,
            @Value("${app.mail.logo-url:}") String logoUrl) {
        this(RestClient.create(), enabled, fromAddress, fromName, appName, apiKey, apiSecret, apiUrl, logoUrl);
    }

    MailjetMailService(
            RestClient restClient,
            boolean enabled,
            String fromAddress,
            String fromName,
            String appName,
            String apiKey,
            String apiSecret,
            String apiUrl,
            String logoUrl) {
        this.restClient = restClient;
        this.enabled = enabled;
        this.fromAddress = fromAddress;
        this.fromName = (fromName == null || fromName.isBlank()) ? appName : fromName;
        this.appName = appName;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.apiSecret = apiSecret == null ? "" : apiSecret.trim();
        this.apiUrl = (apiUrl == null || apiUrl.isBlank()) ? DEFAULT_MAILJET_URL : apiUrl.trim();
        this.logoUrl = logoUrl == null ? "" : logoUrl.trim();
    }

    public boolean isConfigured() {
        return enabled && !apiKey.isBlank() && !apiSecret.isBlank();
    }

    @Override
    public void sendPasswordReset(MailMessage message) {
        if (message == null || message.to() == null || message.to().isBlank()) {
            return;
        }
        String expiresFormatted = TIME_FORMAT.format(message.expiresAt());
        if (!isConfigured()) {
            log.warn("[mailjet TẮT/CHƯA ĐỦ KHÓA] Không gửi thư. Đặt MAIL_ENABLED=true và điền MAILJET_API_KEY/MAILJET_API_SECRET. "
                            + "Liên kết đặt lại mật khẩu cho {}: {} (hết hạn {})",
                    message.to(), message.resetLink(), expiresFormatted);
            return;
        }

        String subject = MailTemplates.passwordResetSubject(appName);
        String textPart = MailTemplates.passwordResetText(appName, message, expiresFormatted);
        String htmlPart = MailTemplates.passwordResetHtml(appName, logoUrl, message, expiresFormatted);

        log.info("Bắt đầu gửi thư đặt lại mật khẩu qua Mailjet: to={}, from={}", message.to(), fromAddress);
        try {
            sendViaMailjet(message.to(), message.fullName(), subject, textPart, htmlPart);
            log.info("Đã gửi thư đặt lại mật khẩu qua Mailjet tới {}", message.to());
        } catch (RestClientResponseException e) {
            log.error("Mailjet trả lỗi HTTP {} khi gửi thư đặt lại mật khẩu tới {}: {}",
                    e.getStatusCode().value(), message.to(), e.getResponseBodyAsString(), e);
            throw e;
        } catch (RestClientException e) {
            log.error("Không thể kết nối Mailjet khi gửi thư đặt lại mật khẩu tới {}: {}",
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
            log.info("[mailjet TẮT/CHƯA ĐỦ KHÓA] Xác nhận đặt vé PNR={} tới {} ({}) — Tổng thanh toán: {} — Vé điện tử:\n{}",
                    bookingCode, to, customerName, totalAmountFormatted, ticketBlock);
            return;
        }

        String displayName = (customerName == null || customerName.isBlank()) ? "Quý khách" : customerName;
        String subject = MailTemplates.bookingSubject(appName, bookingCode);
        String textPart = MailTemplates.bookingText(appName, displayName, bookingCode, totalAmountFormatted, safeLines);
        String htmlPart = MailTemplates.bookingHtml(appName, logoUrl, displayName, bookingCode, totalAmountFormatted, safeLines);

        try {
            sendViaMailjet(to, displayName, subject, textPart, htmlPart);
            log.info("Đã gửi email xác nhận vé điện tử qua Mailjet: PNR={} tới {}", bookingCode, to);
        } catch (RestClientResponseException e) {
            log.warn("Mailjet trả lỗi HTTP {} khi gửi email xác nhận vé điện tử PNR={} tới {}: {}",
                    e.getStatusCode().value(), bookingCode, to, e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.warn("Không thể gửi email xác nhận vé điện tử qua Mailjet PNR={} tới {}: {}",
                    bookingCode, to, e.getMessage());
        }
    }

    @Override
    public void sendEvent(MailEventMessage message) {
        if (message == null || message.to() == null || message.to().isBlank()) {
            return;
        }
        if (!isConfigured()) {
            log.info("[mailjet TẮT/CHƯA ĐỦ KHÓA] Không gửi thư sự kiện {} tới {}: {}",
                    message.kind(), message.to(), message.subject());
            return;
        }
        String textPart = MailTemplates.eventText(appName, message);
        String htmlPart = MailTemplates.eventHtml(appName, logoUrl, message);
        try {
            sendViaMailjet(message.to(), message.fullName(), message.subject(), textPart, htmlPart);
            log.info("Đã gửi thư sự kiện {} qua Mailjet tới {}", message.kind(), message.to());
        } catch (RestClientResponseException e) {
            log.warn("Mailjet trả lỗi HTTP {} khi gửi thư sự kiện {} tới {}: {}",
                    e.getStatusCode().value(), message.kind(), message.to(), e.getResponseBodyAsString());
        } catch (RestClientException e) {
            log.warn("Không gửi được thư sự kiện {} qua Mailjet tới {}: {}",
                    message.kind(), message.to(), e.getMessage());
        }
    }

    private void sendViaMailjet(
            String toEmail,
            String toName,
            String subject,
            String textPart,
            String htmlPart) {
        Map<String, Object> from = new LinkedHashMap<>();
        from.put("Email", fromAddress);
        from.put("Name", fromName);

        Map<String, Object> recipient = new LinkedHashMap<>();
        recipient.put("Email", toEmail);
        if (toName != null && !toName.isBlank()) {
            recipient.put("Name", toName);
        }

        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("From", from);
        msg.put("To", List.of(recipient));
        msg.put("Subject", subject);
        msg.put("TextPart", textPart);
        msg.put("HTMLPart", htmlPart);

        Map<String, Object> payload = Map.of("Messages", List.of(msg));

        restClient.post()
                .uri(apiUrl)
                .header(HttpHeaders.AUTHORIZATION, basicAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    private String basicAuthHeader() {
        String raw = apiKey + ":" + apiSecret;
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
