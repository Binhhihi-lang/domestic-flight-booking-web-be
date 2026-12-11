package com.example.domesticflightbookingwebbackend.api;

import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.config.CustomAccessDeniedHandler;
import com.example.domesticflightbookingwebbackend.config.CustomJwtDecoder;
import com.example.domesticflightbookingwebbackend.config.JwtAuthenticationEntryPoint;
import com.example.domesticflightbookingwebbackend.config.SecurityConfig;
import com.example.domesticflightbookingwebbackend.controller.UserController;
import com.example.domesticflightbookingwebbackend.dto.request.user.CreateUserRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.UserResponse;
import com.example.domesticflightbookingwebbackend.exception.GlobalExceptionHandler;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm thử tích hợp HTTP pipeline & ma trận phân quyền RBAC trên UserController (/api/admin/users). */
@WebMvcTest(UserController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class
})
@DisplayName("UserAdminRbacApiIntegration — Kiểm thử phân quyền RBAC trên API quản trị User")
class UserAdminRbacApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @DisplayName("GET /api/admin/users: chưa đăng nhập bị chặn HTTP 401 Unauthorized (mã 1002)")
    void list_khongCoToken_traVe401Ma1002() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @WithMockUser(authorities = "FLIGHT_READ")
    @DisplayName("GET /api/admin/users: thiếu quyền USER_READ bị chặn HTTP 403 Forbidden (mã 1003)")
    void list_thieuQuyenUserRead_traVe403Ma1003() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("GET /api/admin/users: đủ quyền USER_READ trả HTTP 200 kèm PageData snake_case")
    void list_coQuyenUserRead_traVe200VaPageDataSnakeCase() throws Exception {
        // Arrange
        UserResponse user = sampleUserResponse(10L, "staff@vinafly.vn", "Lê Nhân Viên");
        PageData<UserResponse> pageData = new PageData<>(
                List.of(user),
                new PageData.Pagination(1, 10, 1L, 1));
        when(userService.list(any(), any(), any())).thenReturn(pageData);

        // Act & Assert
        mockMvc.perform(get("/api/admin/users?page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.items[0].email").value("staff@vinafly.vn"))
                .andExpect(jsonPath("$.data.items[0].full_name").value("Lê Nhân Viên"))
                .andExpect(jsonPath("$.data.pagination.total_items").value(1))
                .andExpect(jsonPath("$.data.pagination.total_pages").value(1));
    }

    @Test
    @WithMockUser(authorities = "USER_READ_DETAIL")
    @DisplayName("GET /api/admin/users/{id}: không tìm thấy user trả HTTP 404 Not Found (mã 1004)")
    void getById_khongTonTai_traVe404Ma1004() throws Exception {
        // Arrange
        when(userService.getById(99999L)).thenThrow(new ResourceNotFoundException("Không tìm thấy người dùng"));

        // Act & Assert
        mockMvc.perform(get("/api/admin/users/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(1004));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("POST /api/admin/users: thiếu quyền USER_CREATE bị chặn HTTP 403 Forbidden (mã 1003)")
    void create_thieuQuyenUserCreate_traVe403Ma1003() throws Exception {
        String body = """
                {
                  "email": "newstaff@vinafly.vn",
                  "password": "Password@123",
                  "full_name": "Nhân Viên Mới",
                  "phone": "0909998888",
                  "status": "ACTIVE",
                  "roles": ["STAFF"]
                }
                """;

        mockMvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @WithMockUser(authorities = "USER_CREATE")
    @DisplayName("POST /api/admin/users: đủ quyền nhưng payload không hợp lệ trả HTTP 400 (mã 1001)")
    void create_duQuyenNhungDuLieuSai_traVe400Ma1001() throws Exception {
        String invalidBody = """
                {
                  "email": "khong-phai-email",
                  "password": "123",
                  "full_name": "",
                  "roles": []
                }
                """;

        mockMvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @WithMockUser(authorities = "USER_CREATE")
    @DisplayName("POST /api/admin/users: đủ quyền USER_CREATE và dữ liệu hợp lệ trả HTTP 201 Created")
    void create_duQuyenVaDuLieuHopLe_traVe201Created() throws Exception {
        // Arrange
        UserResponse created = sampleUserResponse(25L, "newstaff@vinafly.vn", "Nhân Viên Mới");
        when(userService.create(any(CreateUserRequest.class))).thenReturn(created);
        String body = """
                {
                  "email": "newstaff@vinafly.vn",
                  "password": "Password@123",
                  "full_name": "Nhân Viên Mới",
                  "phone": "0909998888",
                  "status": "ACTIVE",
                  "roles": ["STAFF"]
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.id").value(25))
                .andExpect(jsonPath("$.data.email").value("newstaff@vinafly.vn"))
                .andExpect(jsonPath("$.data.full_name").value("Nhân Viên Mới"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("DELETE /api/admin/users/{id}: thiếu quyền USER_DELETE bị chặn HTTP 403 Forbidden (mã 1003)")
    void delete_thieuQuyenUserDelete_traVe403Ma1003() throws Exception {
        mockMvc.perform(delete("/api/admin/users/5"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @WithMockUser(authorities = "USER_DELETE")
    @DisplayName("DELETE /api/admin/users/{id}: đủ quyền USER_DELETE trả HTTP 200 và gọi userService.delete")
    void delete_duQuyenUserDelete_traVe200ThanhCong() throws Exception {
        mockMvc.perform(delete("/api/admin/users/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        verify(userService).delete(5L);
    }

    private UserResponse sampleUserResponse(Long id, String email, String fullName) {
        return new UserResponse(
                id,
                email,
                fullName,
                "0909998888",
                null,
                "ACTIVE",
                List.of("STAFF"),
                LocalDateTime.of(2026, 12, 10, 10, 0));
    }
}
