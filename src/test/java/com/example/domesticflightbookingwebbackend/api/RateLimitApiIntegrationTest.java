package com.example.domesticflightbookingwebbackend.api;

import com.example.domesticflightbookingwebbackend.config.CustomAccessDeniedHandler;
import com.example.domesticflightbookingwebbackend.config.CustomJwtDecoder;
import com.example.domesticflightbookingwebbackend.config.JwtAuthenticationEntryPoint;
import com.example.domesticflightbookingwebbackend.config.RateLimitProperties;
import com.example.domesticflightbookingwebbackend.config.SecurityConfig;
import com.example.domesticflightbookingwebbackend.controller.AuthController;
import com.example.domesticflightbookingwebbackend.dto.request.auth.LoginRequest;
import com.example.domesticflightbookingwebbackend.dto.response.auth.AuthenticatedUserResponse;
import com.example.domesticflightbookingwebbackend.dto.response.auth.LoginResponse;
import com.example.domesticflightbookingwebbackend.exception.GlobalExceptionHandler;
import com.example.domesticflightbookingwebbackend.security.RateLimitFilter;
import com.example.domesticflightbookingwebbackend.security.RateLimitService;
import com.example.domesticflightbookingwebbackend.security.UserDetailsServiceImpl;
import com.example.domesticflightbookingwebbackend.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        RateLimitProperties.class,
        RateLimitService.class,
        RateLimitFilter.class
})
@TestPropertySource(properties = {
        "app.rate-limit.enabled=true",
        "app.rate-limit.trust-proxy-headers=true",
        "app.rate-limit.auth.max-requests=2",
        "app.rate-limit.auth.window-seconds=60"
})
@DisplayName("RateLimitApiIntegration — Kiểm thử HTTP 429 Too Many Requests trên chuỗi Filter")
class RateLimitApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RateLimitService rateLimitService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @BeforeEach
    void setUp() {
        rateLimitService.clearLocalBuckets();
        when(authService.login(any(LoginRequest.class))).thenReturn(new LoginResponse(
                "access-token",
                "refresh-token",
                "Bearer",
                900L,
                new AuthenticatedUserResponse(1L, "khach@vinafly.vn", "Khách Hàng", null, null, null, List.of("CUSTOMER"), List.of())));
    }

    @Test
    @DisplayName("POST /api/auth/login: vượt quá giới hạn trả HTTP 429, header Retry-After và code 1009")
    void login_vuotQuaGioiHan_traVe429VaCode1009() throws Exception {
        String body = """
                {
                  "email": "khach@vinafly.vn",
                  "password": "Password@123"
                }
                """;

        // 2 request đầu nằm trong ngưỡng cho phép
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "2"))
                .andExpect(header().string("X-RateLimit-Remaining", "1"));

        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "0"));

        // Request thứ 3 từ cùng IP bị chặn 429 Too Many Requests
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().string("X-RateLimit-Limit", "2"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(jsonPath("$.code").value(1009))
                .andExpect(jsonPath("$.data").isEmpty());

        // IP khác không bị ảnh hưởng
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "1"));
    }
}
