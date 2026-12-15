package com.example.domesticflightbookingwebbackend.exception;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler — Chuẩn hóa mã lỗi HTTP và mã nghiệp vụ ApiResponse")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("handleAppException: BusinessException trả về HTTP 409 Conflict và mã lỗi 1006")
    void handleAppException_businessException_traMa1006VaHttp409() {
        BusinessException ex = new BusinessException("Ngày kết thúc phải sau ngày bắt đầu");

        ResponseEntity<ApiResponse<Void>> response = handler.handleAppException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(1006);
        assertThat(response.getBody().getMessage()).isEqualTo("Ngày kết thúc phải sau ngày bắt đầu");
        assertThat(response.getBody().getData()).isNull();
    }

    @Test
    @DisplayName("handleAppException: ResourceNotFoundException trả về HTTP 404 Not Found và mã lỗi 1004")
    void handleAppException_resourceNotFound_traMa1004VaHttp404() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Hãng bay không tồn tại");

        ResponseEntity<ApiResponse<Void>> response = handler.handleAppException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getCode()).isEqualTo(1004);
    }

    @Test
    @DisplayName("handleAppException: DuplicateResourceException trả về HTTP 409 Conflict và mã lỗi 1005")
    void handleAppException_duplicateResource_traMa1005VaHttp409() {
        DuplicateResourceException ex = new DuplicateResourceException("Mã hãng đã tồn tại");

        ResponseEntity<ApiResponse<Void>> response = handler.handleAppException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getCode()).isEqualTo(1005);
    }

    @Test
    @DisplayName("handleValidation: lỗi @Valid trả về HTTP 400 Bad Request, mã 1001 và chi tiết từng trường")
    void handleValidation_loiDuLieuDauVao_traMa1001VoiMangFieldError() throws Exception {
        MethodArgumentNotValidException ex = buildValidationException();

        ResponseEntity<ApiResponse<List<GlobalExceptionHandler.FieldErrorDetail>>> response =
                handler.handleValidation(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(1001);

        List<GlobalExceptionHandler.FieldErrorDetail> errors = response.getBody().getData();
        assertThat(errors).isNotNull();
        assertThat(errors).extracting(GlobalExceptionHandler.FieldErrorDetail::field)
                .containsExactlyInAnyOrder("email", "full_name");
        assertThat(errors).extracting(GlobalExceptionHandler.FieldErrorDetail::message)
                .containsExactlyInAnyOrder("Email không đúng định dạng", "Không được để trống");
    }

    @Test
    @DisplayName("handleUncaught: lỗi không lường trước trả về HTTP 500, mã 9999 và ẩn chi tiết nội bộ")
    void handleUncaught_ngoaiLeHeThong_traMa9999VaKhongLoChiTiet() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleUncaught(new IllegalStateException("chi tiết nội bộ nhạy cảm"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getCode()).isEqualTo(9999);
        assertThat(response.getBody().getMessage()).doesNotContain("chi tiết nội bộ nhạy cảm");
    }

    @Test
    @DisplayName("handleNoHandler: đường dẫn không tồn tại trả về HTTP 404 (1004) thay vì lỗi 500 (9999)")
    void handleNoHandler_duongDanKhongTonTai_traMa1004ChuKhongPhai9999() {
        // Spring 6 ném NoResourceFoundException khi path không khớp handler nào —
        // phải map thành 1004, không được để rơi vào handler Exception chung (9999).
        NoResourceFoundException ex = new NoResourceFoundException(
                org.springframework.http.HttpMethod.GET, "api/khong-ton-tai", "/api/khong-ton-tai");

        ResponseEntity<ApiResponse<Void>> response = handler.handleNoHandler(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getCode()).isEqualTo(1004);
    }

    private MethodArgumentNotValidException buildValidationException() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "email", "Email không đúng định dạng"));
        bindingResult.addError(new FieldError("request", "full_name", "Không được để trống"));

        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("dummy", String.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        return new MethodArgumentNotValidException(parameter, bindingResult);
    }

    @SuppressWarnings("unused")
    private void dummy(String arg) {
    }
}
