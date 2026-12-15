package com.example.domesticflightbookingwebbackend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cấu hình ngưỡng giới hạn tần suất gọi API (Rate Limiting) theo nhóm endpoint.
 *
 * <p>Mọi ngưỡng đều có thể ghi đè qua biến môi trường hoặc {@code application.properties}
 * dưới tiền tố {@code app.rate-limit.*}.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    /** Bật/tắt Rate Limiting toàn cục. */
    private boolean enabled = true;

    /** Đọc IP thật từ header proxy ({@code X-Forwarded-For}, {@code X-Real-IP}) khi chạy sau Nginx/Cloudflare. */
    private boolean trustProxyHeaders = true;

    /** Nhóm xác thực công khai: login, register, forgot-password, reset-password, google. */
    private Rule auth = new Rule(15, 60);

    /** Nhóm tìm kiếm chuyến bay & tra cứu công khai. */
    private Rule publicSearch = new Rule(60, 60);

    /** Nhóm thao tác tạo/giữ ghế/thanh toán đơn đặt vé. */
    private Rule bookingMutation = new Rule(30, 60);

    /** Nhóm các API còn lại dưới {@code /api/**}. */
    private Rule defaultApi = new Rule(180, 60);

    @Getter
    @Setter
    public static class Rule {
        private long maxRequests;
        private long windowSeconds;

        public Rule() {
        }

        public Rule(long maxRequests, long windowSeconds) {
            this.maxRequests = maxRequests;
            this.windowSeconds = windowSeconds;
        }
    }
}
