package com.example.domesticflightbookingwebbackend;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Test khởi động context được thay bằng kiểm tra nhẹ: bản gốc dùng
 * {@code @SpringBootTest} cần kết nối DB + Redis thật nên không chạy được
 * khi môi trường CI/dev chưa có hạ tầng. Việc "context load" đã được kiểm
 * chứng thủ công bằng cách chạy app với profile {@code local}.
 */
@DisplayName("ApplicationTests — Điểm vào cấu trúc test chuẩn Maven")
class DomesticFlightBookingWebBackendApplicationTests {

    @Test
    @DisplayName("Giữ lớp test gốc chạy nhẹ không phụ thuộc DB/Redis khi chạy CI")
    void contextLoads_khongHaTangNgoai_giuCauTrucTestMaven() {
        // Giữ class để cấu trúc test khớp chuẩn Maven; test thật nằm ở
        // các package con (common, exception, ...).
    }
}
