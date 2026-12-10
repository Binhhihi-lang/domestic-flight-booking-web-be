package com.example.domesticflightbookingwebbackend.service.mail;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("BrevoMailService — Gửi email đặt lại mật khẩu và xác nhận vé qua Brevo v3")
class BrevoMailServiceTest {

    private RecordingRequestFactory requestFactory;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        requestFactory = new RecordingRequestFactory();
        restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    @Test
    @DisplayName("sendPasswordReset: không gọi HTTP khi dịch vụ mail bị tắt hoặc thiếu khóa")
    void sendPasswordReset_mailDisabledHoacThieuKey_khongGoiHttp() {
        BrevoMailService disabledService = new BrevoMailService(
                restClient,
                false,
                "sender@vinafly.vn",
                "VinaFly",
                "VinaFly",
                "xkeysib-123",
                BrevoMailService.DEFAULT_BREVO_URL, "https://vinafly.vn/logo-vinafly.png");
        assertThat(disabledService.isConfigured()).isFalse();

        disabledService.sendPasswordReset(new MailMessage(
                "khach@vinafly.vn",
                "Nguyễn Văn A",
                "https://vinafly.vn/forgot-password?token=abc123",
                Instant.parse("2026-11-29T15:00:00Z")));

        assertThat(requestFactory.callCount).isZero();
    }

    @Test
    @DisplayName("sendPasswordReset: gửi đúng header api-key và payload HTML/text tới Brevo v3")
    void sendPasswordReset_cauHinhDayDu_goiBrevoV3VoiHeaderVaPayloadChuan() {
        BrevoMailService service = new BrevoMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "xkeysib-test-key-999",
                BrevoMailService.DEFAULT_BREVO_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThat(service.isConfigured()).isTrue();

        service.sendPasswordReset(new MailMessage(
                "customer@example.com",
                "Chu Bình",
                "http://localhost:4200/forgot-password?token=tok-999",
                Instant.parse("2026-11-29T15:30:00Z")));

        assertThat(requestFactory.callCount).isEqualTo(1);
        assertThat(requestFactory.lastMethod).isEqualTo(HttpMethod.POST);
        assertThat(requestFactory.lastUri).isEqualTo(URI.create("https://api.brevo.com/v3/smtp/email"));
        assertThat(requestFactory.lastHeaders.getFirst("api-key")).isEqualTo("xkeysib-test-key-999");
        assertThat(requestFactory.lastHeaders.getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        String body = requestFactory.lastRequestBody();
        assertThat(body)
                .contains("\"sender\"")
                .contains("\"chutienbinh060205@gmail.com\"")
                .contains("\"customer@example.com\"")
                .contains("Chu Bình")
                .contains("[VinaFly] Đặt lại mật khẩu")
                .contains("http://localhost:4200/forgot-password?token=tok-999")
                .contains("\"textContent\"")
                .contains("\"htmlContent\"");
    }

    @Test
    @DisplayName("sendPasswordReset: ném RestClientResponseException khi Brevo trả lỗi 401 Unauthorized")
    void sendPasswordReset_brevoTra401_nemRestClientResponseException() {
        requestFactory.responseStatus = HttpStatus.UNAUTHORIZED;
        requestFactory.responseBody = "{\"code\":\"unauthorized\",\"message\":\"Key not found\"}";

        BrevoMailService service = new BrevoMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "xkeysib-invalid",
                BrevoMailService.DEFAULT_BREVO_URL, "https://vinafly.vn/logo-vinafly.png");

        MailMessage msg = new MailMessage(
                "customer@example.com",
                "Chu Bình",
                "http://localhost:4200/forgot-password?token=tok-999",
                Instant.parse("2026-11-29T15:30:00Z"));

        assertThatThrownBy(() -> service.sendPasswordReset(msg))
                .isInstanceOf(RestClientResponseException.class);
    }

    @Test
    @DisplayName("sendBookingConfirmation: gửi email xác nhận kèm mã đặt chỗ PNR và danh sách vé điện tử")
    void sendBookingConfirmation_cauHinhDayDu_guiMaPnrVaDanhSachVe() {
        BrevoMailService service = new BrevoMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "xkeysib-test-key-999",
                BrevoMailService.DEFAULT_BREVO_URL, "https://vinafly.vn/logo-vinafly.png");

        List<String> tickets = List.of(
                "  * Vé 738-1234567 | Chặng VN210 (SGN -> HAN) | Hành khách: CHU BINH (ADULT) | Ghế 12A");

        service.sendBookingConfirmation(
                "customer@example.com",
                "Chu Bình",
                "AB3K9F",
                "1.725.000đ",
                tickets);

        assertThat(requestFactory.callCount).isEqualTo(1);
        String body = requestFactory.lastRequestBody();
        assertThat(body)
                .contains("[VinaFly] Xác nhận đặt vé điện tử — Mã đặt chỗ PNR: AB3K9F")
                .contains("AB3K9F")
                .contains("1.725.000đ")
                .contains("738-1234567");
    }

    @Test
    @DisplayName("sendBookingConfirmation: nuốt lỗi HTTP từ Brevo để không làm hỏng giao dịch xuất vé")
    void sendBookingConfirmation_brevoTraLoiHttp_khongNemException() {
        requestFactory.responseStatus = HttpStatus.BAD_REQUEST;
        requestFactory.responseBody = "{\"code\":\"invalid_parameter\",\"message\":\"Sender is invalid\"}";

        BrevoMailService service = new BrevoMailService(
                restClient,
                true,
                "unverified@vinafly.local",
                "VinaFly",
                "VinaFly",
                "xkeysib-test-key-999",
                BrevoMailService.DEFAULT_BREVO_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThatCode(() -> service.sendBookingConfirmation(
                "customer@example.com",
                "Chu Bình",
                "AB3K9F",
                "1.500.000đ",
                List.of("Vé 738-1111111")))
                .doesNotThrowAnyException();

        assertThat(requestFactory.callCount).isEqualTo(1);
    }

    private static final class RecordingRequestFactory implements ClientHttpRequestFactory {
        int callCount = 0;
        URI lastUri;
        HttpMethod lastMethod;
        HttpHeaders lastHeaders;
        ByteArrayOutputStream lastBodyStream;
        HttpStatus responseStatus = HttpStatus.CREATED;
        String responseBody = "{\"messageId\":\"<20261129@smtp-relay.mailin.fr>\"}";

        String lastRequestBody() {
            return lastBodyStream == null ? "" : lastBodyStream.toString(StandardCharsets.UTF_8);
        }

        @Override
        public ClientHttpRequest createRequest(URI uri, HttpMethod httpMethod) {
            this.callCount++;
            this.lastUri = uri;
            this.lastMethod = httpMethod;
            this.lastHeaders = new HttpHeaders();
            this.lastBodyStream = new ByteArrayOutputStream();

            return new ClientHttpRequest() {
                @Override
                public HttpMethod getMethod() {
                    return httpMethod;
                }

                @Override
                public URI getURI() {
                    return uri;
                }

                @Override
                public java.util.Map<String, Object> getAttributes() {
                    return new java.util.HashMap<>();
                }

                @Override
                public HttpHeaders getHeaders() {
                    return lastHeaders;
                }

                @Override
                public OutputStream getBody() {
                    return lastBodyStream;
                }

                @Override
                public ClientHttpResponse execute() {
                    byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
                    HttpHeaders respHeaders = new HttpHeaders();
                    respHeaders.setContentType(MediaType.APPLICATION_JSON);
                    respHeaders.setContentLength(bytes.length);
                    return new ClientHttpResponse() {
                        @Override
                        public HttpStatusCode getStatusCode() {
                            return responseStatus;
                        }

                        @Override
                        public String getStatusText() {
                            return responseStatus.getReasonPhrase();
                        }

                        @Override
                        public void close() {
                        }

                        @Override
                        public InputStream getBody() {
                            return new ByteArrayInputStream(bytes);
                        }

                        @Override
                        public HttpHeaders getHeaders() {
                            return respHeaders;
                        }
                    };
                }
            };
        }
    }
}
