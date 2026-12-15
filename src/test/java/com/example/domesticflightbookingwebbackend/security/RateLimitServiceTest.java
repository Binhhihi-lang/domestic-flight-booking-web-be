package com.example.domesticflightbookingwebbackend.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RateLimitService — Kiểm thử giới hạn tần suất bằng Redis và fallback in-memory")
class RateLimitServiceTest {

    @Mock
    private ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Test
    @DisplayName("Redis hoạt động: request trong ngưỡng được cho phép và tính đúng remaining")
    @SuppressWarnings("unchecked")
    void checkAndConsume_redisTrongNguong_choPhepVaTraRemaining() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), eq("60")))
                .thenReturn(List.of(3L, 45L));

        RateLimitService service = new RateLimitService(redisTemplateProvider);
        RateLimitService.RateLimitDecision decision = service.checkAndConsume("auth", "1.2.3.4", 15, 60);

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.limit()).isEqualTo(15);
        assertThat(decision.remaining()).isEqualTo(12);
        assertThat(decision.retryAfterSeconds()).isZero();
    }

    @Test
    @DisplayName("Redis hoạt động: request vượt ngưỡng bị chặn và trả retryAfterSeconds")
    @SuppressWarnings("unchecked")
    void checkAndConsume_redisVuotNguong_tuChoiVaTraRetryAfter() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), eq("60")))
                .thenReturn(List.of(16L, 38L));

        RateLimitService service = new RateLimitService(redisTemplateProvider);
        RateLimitService.RateLimitDecision decision = service.checkAndConsume("auth", "1.2.3.4", 15, 60);

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.remaining()).isZero();
        assertThat(decision.retryAfterSeconds()).isEqualTo(38L);
    }

    @Test
    @DisplayName("Redis lỗi kết nối: tự động chuyển sang bộ đếm in-memory và vẫn chặn khi vượt ngưỡng")
    @SuppressWarnings("unchecked")
    void checkAndConsume_redisLoiKetNoi_fallbackInMemoryVaChanKhiVuotNguong() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), eq("60")))
                .thenThrow(new RuntimeException("Redis connection refused"));

        RateLimitService service = new RateLimitService(redisTemplateProvider);

        RateLimitService.RateLimitDecision r1 = service.checkAndConsume("auth", "9.9.9.9", 2, 60);
        RateLimitService.RateLimitDecision r2 = service.checkAndConsume("auth", "9.9.9.9", 2, 60);
        RateLimitService.RateLimitDecision r3 = service.checkAndConsume("auth", "9.9.9.9", 2, 60);

        assertThat(r1.allowed()).isTrue();
        assertThat(r1.remaining()).isEqualTo(1);
        assertThat(r2.allowed()).isTrue();
        assertThat(r2.remaining()).isZero();
        assertThat(r3.allowed()).isFalse();
        assertThat(r3.retryAfterSeconds()).isBetween(1L, 60L);
    }
}
