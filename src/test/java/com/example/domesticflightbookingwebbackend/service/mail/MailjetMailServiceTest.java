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
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MailjetMailService — Gửi email qua Mailjet v3.1 với Basic Auth và xử lý lỗi an toàn")
class MailjetMailServiceTest {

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
    @DisplayName("sendPasswordReset: không gọi HTTP khi tính năng gửi mail đang tắt")
    void sendPasswordReset_mailDisabled_khongGoiHttp() {
        MailjetMailService service = new MailjetMailService(
                restClient,
                false,
                "sender@vinafly.vn",
                "VinaFly",
                "VinaFly",
                "api-key-123",
                "api-secret-456",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThat(service.isConfigured()).isFalse();

        service.sendPasswordReset(new MailMessage(
                "khach@vinafly.vn",
                "Nguyễn Văn A",
                "https://vinafly.vn/forgot-password?token=abc123",
                Instant.parse("2026-11-29T15:00:00Z")));

        assertThat(requestFactory.callCount).isZero();
    }

    @Test
    @DisplayName("sendPasswordReset: không gọi HTTP khi thiếu API key của Mailjet")
    void sendPasswordReset_thieuApiKey_khongGoiHttp() {
        MailjetMailService service = new MailjetMailService(
                restClient,
                true,
                "sender@vinafly.vn",
                "VinaFly",
                "VinaFly",
                "",
                "api-secret-456",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThat(service.isConfigured()).isFalse();

        service.sendPasswordReset(new MailMessage(
                "khach@vinafly.vn",
                "Nguyễn Văn A",
                "https://vinafly.vn/forgot-password?token=abc123",
                Instant.parse("2026-11-29T15:00:00Z")));

        assertThat(requestFactory.callCount).isZero();
    }

    @Test
    @DisplayName("sendPasswordReset: gửi Basic Auth và payload Messages chuẩn tới Mailjet v3.1")
    void sendPasswordReset_cauHinhDayDu_goiMailjetV31VoiBasicAuthChuan() {
        MailjetMailService service = new MailjetMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "mj-key-01",
                "mj-secret-02",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThat(service.isConfigured()).isTrue();

        service.sendPasswordReset(new MailMessage(
                "customer@example.com",
                "Chu Bình",
                "http://localhost:4200/forgot-password?token=tok-999",
                Instant.parse("2026-11-29T15:30:00Z")));

        assertThat(requestFactory.callCount).isEqualTo(1);
        assertThat(requestFactory.lastMethod).isEqualTo(HttpMethod.POST);
        assertThat(requestFactory.lastUri).isEqualTo(URI.create("https://api.mailjet.com/v3.1/send"));

        String expectedBasic = "Basic " + Base64.getEncoder()
                .encodeToString("mj-key-01:mj-secret-02".getBytes(StandardCharsets.UTF_8));
        assertThat(requestFactory.lastHeaders.getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo(expectedBasic);
        assertThat(requestFactory.lastHeaders.getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        String body = requestFactory.lastRequestBody();
        assertThat(body)
                .contains("\"Messages\"")
                .contains("\"chutienbinh060205@gmail.com\"")
                .contains("\"customer@example.com\"")
                .contains("Chu Bình")
                .contains("[VinaFly] Đặt lại mật khẩu")
                .contains("http://localhost:4200/forgot-password?token=tok-999")
                .contains("\"TextPart\"")
                .contains("\"HTMLPart\"");
    }

    @Test
    @DisplayName("sendPasswordReset: ném RestClientResponseException khi Mailjet trả về 401 Unauthorized")
    void sendPasswordReset_mailjetTra401_nemRestClientResponseException() {
        requestFactory.responseStatus = HttpStatus.UNAUTHORIZED;
        requestFactory.responseBody = "{\"ErrorMessage\":\"API key authentication/authorization failure\"}";

        MailjetMailService service = new MailjetMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "wrong-key",
                "wrong-secret",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        MailMessage msg = new MailMessage(
                "customer@example.com",
                "Chu Bình",
                "http://localhost:4200/forgot-password?token=tok-999",
                Instant.parse("2026-11-29T15:30:00Z"));

        assertThatThrownBy(() -> service.sendPasswordReset(msg))
                .isInstanceOf(RestClientResponseException.class);
    }

    @Test
    @DisplayName("sendBookingConfirmation: gửi email xác nhận vé điện tử qua Mailjet chứa đủ mã PNR")
    void sendBookingConfirmation_cauHinhDayDu_guiMaPnrVaDanhSachVe() {
        MailjetMailService service = new MailjetMailService(
                restClient,
                true,
                "chutienbinh060205@gmail.com",
                "VinaFly",
                "VinaFly",
                "mj-key-01",
                "mj-secret-02",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        List<String> tickets = List.of(
                "  * Vé 738-1234567 | Chặng VN210 (SGN -> HAN) | Hành khách: CHU BINH (ADULT) | Ghế 12A",
                "  * Vé 738-7654321 | Chặng VN215 (HAN -> SGN) | Hành khách: CHU BINH (ADULT) | Ghế 14C");

        service.sendBookingConfirmation(
                "customer@example.com",
                "Chu Bình",
                "AB3K9F",
                "3.450.000đ",
                tickets);

        assertThat(requestFactory.callCount).isEqualTo(1);
        String body = requestFactory.lastRequestBody();
        assertThat(body)
                .contains("[VinaFly] Xác nhận đặt vé điện tử — Mã đặt chỗ PNR: AB3K9F")
                .contains("AB3K9F")
                .contains("3.450.000đ")
                .contains("738-1234567")
                .contains("738-7654321")
                .contains("VN210");
    }

    @Test
    @DisplayName("sendBookingConfirmation: không ném exception khi Mailjet lỗi để giao dịch xuất vé vẫn hoàn tất")
    void sendBookingConfirmation_mailjetTraLoiHttp_khongNemException() {
        requestFactory.responseStatus = HttpStatus.BAD_REQUEST;
        requestFactory.responseBody = "{\"ErrorMessage\":\"Sender address is not validated\"}";

        MailjetMailService service = new MailjetMailService(
                restClient,
                true,
                "unverified@vinafly.local",
                "VinaFly",
                "VinaFly",
                "mj-key-01",
                "mj-secret-02",
                MailjetMailService.DEFAULT_MAILJET_URL, "https://vinafly.vn/logo-vinafly.png");

        assertThatCode(() -> service.sendBookingConfirmation(
                "customer@example.com",
                "Chu Bình",
                "AB3K9F",
                "1.500.000đ",
                List.of("Vé 738-1111111")))
                .doesNotThrowAnyException();

        assertThat(requestFactory.callCount).isEqualTo(1);
    }

    /**
     * RequestFactory giả lập trong bộ nhớ để kiểm thử độc lập không cần mạng.
     */
    private static final class RecordingRequestFactory implements ClientHttpRequestFactory {
        int callCount = 0;
        URI lastUri;
        HttpMethod lastMethod;
        HttpHeaders lastHeaders;
        ByteArrayOutputStream lastBodyStream;
        HttpStatus responseStatus = HttpStatus.OK;
        String responseBody = "{\"Messages\":[{\"Status\":\"success\"}]}";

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
