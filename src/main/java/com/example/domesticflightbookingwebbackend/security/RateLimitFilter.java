package com.example.domesticflightbookingwebbackend.security;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import com.example.domesticflightbookingwebbackend.config.RateLimitProperties;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Set;

/**
 * Filter giới hạn tần suất gọi API (Rate Limiting) chống brute-force và spam.
 *
 * <p>Chạy trước tầng Controller và Spring Security để chặn sớm request vượt ngưỡng,
 * trả chuẩn {@code HTTP 429 Too Many Requests}, header {@code X-RateLimit-Limit},
 * {@code X-RateLimit-Remaining}, {@code Retry-After} và body {@link ApiResponse} mã {@code 1009}.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> AUTH_PATHS = Set.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/forgot-password",
            "/api/auth/reset-password",
            "/api/auth/google"
    );

    private final ObjectProvider<RateLimitProperties> propertiesProvider;
    private final ObjectProvider<RateLimitService> rateLimitServiceProvider;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        RateLimitProperties props = propertiesProvider.getIfAvailable();
        if (props == null || !props.isEnabled() || rateLimitServiceProvider.getIfAvailable() == null) {
            return true;
        }
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) {
            return true;
        }
        // Không chặn callback/webhook từ cổng thanh toán để tránh mất xác nhận giao dịch
        return path.startsWith("/api/payments/vnpay/")
                || path.startsWith("/api/payments/payos/")
                || path.equals("/api/payments/callback");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        RateLimitProperties props = propertiesProvider.getIfAvailable();
        RateLimitService service = rateLimitServiceProvider.getIfAvailable();
        if (props == null || service == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String method = request.getMethod();
        BucketRule bucketRule = resolveBucket(props, method, path);
        String clientIp = resolveClientIp(props, request);

        RateLimitService.RateLimitDecision decision = service.checkAndConsume(
                bucketRule.bucket(),
                clientIp,
                bucketRule.rule().getMaxRequests(),
                bucketRule.rule().getWindowSeconds());

        response.setHeader("X-RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));

        if (!decision.allowed()) {
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            response.setStatus(ErrorCode.TOO_MANY_REQUESTS.getHttpStatus().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");

            String message = "Bạn gửi yêu cầu quá nhanh, vui lòng thử lại sau "
                    + decision.retryAfterSeconds() + " giây";
            response.getWriter().write(objectMapper.writeValueAsString(
                    ApiResponse.error(ErrorCode.TOO_MANY_REQUESTS, message)));
            response.flushBuffer();

            log.warn("Rate limit exceeded: bucket={}, ip={}, method={}, path={}, retryAfter={}s",
                    bucketRule.bucket(), clientIp, method, path, decision.retryAfterSeconds());
            return;
        }

        filterChain.doFilter(request, response);
    }

    private BucketRule resolveBucket(RateLimitProperties props, String method, String path) {
        if (HttpMethod.POST.matches(method) && AUTH_PATHS.contains(path)) {
            return new BucketRule("auth", props.getAuth());
        }
        if (HttpMethod.GET.matches(method)
                && (path.startsWith("/api/public/flights")
                || path.equals("/api/public/bookings/lookup")
                || path.equals("/api/public/e-tickets/verify"))) {
            return new BucketRule("public_search", props.getPublicSearch());
        }
        if (HttpMethod.POST.matches(method) && path.startsWith("/api/bookings")) {
            return new BucketRule("booking_mutation", props.getBookingMutation());
        }
        return new BucketRule("default", props.getDefaultApi());
    }

    private String resolveClientIp(RateLimitProperties props, HttpServletRequest request) {
        if (props.isTrustProxyHeaders()) {
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                int comma = xff.indexOf(',');
                String firstIp = comma >= 0 ? xff.substring(0, comma).trim() : xff.trim();
                if (!firstIp.isBlank()) {
                    return firstIp;
                }
            }
            String realIp = request.getHeader("X-Real-IP");
            if (realIp != null && !realIp.isBlank()) {
                return realIp.trim();
            }
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr == null || remoteAddr.isBlank()) ? "unknown" : remoteAddr;
    }

    private record BucketRule(String bucket, RateLimitProperties.Rule rule) {
    }
}
