package com.example.domesticflightbookingwebbackend.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dịch vụ đếm và kiểm tra giới hạn tần suất (Fixed Window) dựa trên Redis Lua Script nguyên tử.
 *
 * <p>Khi Redis tạm thời không khả dụng (hoặc chạy test không có Redis), tự động chuyển sang bộ đếm
 * cục bộ trong bộ nhớ (in-memory fallback) để không làm gián đoạn dịch vụ.
 */
@Slf4j
@Service
public class RateLimitService {

    private static final String KEY_PREFIX = "rate_limit:";
    private static final int MAX_LOCAL_BUCKETS = 10_000;

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> FIXED_WINDOW_SCRIPT = createScript();

    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ConcurrentHashMap<String, LocalWindow> localWindows = new ConcurrentHashMap<>();

    public RateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplateProvider = redisTemplateProvider;
    }

    /**
     * Tiêu thụ 1 lượt gọi cho {@code bucket} của {@code clientId}.
     */
    public RateLimitDecision checkAndConsume(String bucket, String clientId, long maxRequests, long windowSeconds) {
        if (maxRequests <= 0 || windowSeconds <= 0) {
            return new RateLimitDecision(true, maxRequests, maxRequests, 0);
        }
        String key = KEY_PREFIX + bucket + ":" + clientId;
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate != null) {
            try {
                @SuppressWarnings("unchecked")
                List<Long> result = (List<Long>) redisTemplate.execute(
                        FIXED_WINDOW_SCRIPT,
                        List.of(key),
                        String.valueOf(windowSeconds));
                if (result != null && result.size() >= 2) {
                    long count = result.get(0);
                    long ttl = Math.max(1L, result.get(1));
                    boolean allowed = count <= maxRequests;
                    long remaining = Math.max(0L, maxRequests - count);
                    return new RateLimitDecision(allowed, maxRequests, remaining, allowed ? 0L : ttl);
                }
            } catch (Exception ex) {
                log.warn("Redis rate limit gặp lỗi ({}), chuyển sang bộ đếm in-memory tạm thời", ex.getMessage());
            }
        }
        return checkLocal(key, maxRequests, windowSeconds);
    }

    private RateLimitDecision checkLocal(String key, long maxRequests, long windowSeconds) {
        long nowMillis = System.currentTimeMillis();
        long windowMillis = windowSeconds * 1000L;

        if (localWindows.size() > MAX_LOCAL_BUCKETS) {
            localWindows.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis <= nowMillis);
        }

        LocalWindow updated = localWindows.compute(key, (k, existing) -> {
            if (existing == null || existing.expiresAtMillis <= nowMillis) {
                return new LocalWindow(1L, nowMillis + windowMillis);
            }
            return new LocalWindow(existing.count + 1L, existing.expiresAtMillis);
        });

        boolean allowed = updated.count <= maxRequests;
        long remaining = Math.max(0L, maxRequests - updated.count);
        long retryAfterSeconds = allowed
                ? 0L
                : Math.max(1L, (updated.expiresAtMillis - nowMillis + 999L) / 1000L);
        return new RateLimitDecision(allowed, maxRequests, remaining, retryAfterSeconds);
    }

    /** Xóa bộ đếm in-memory (phục vụ kiểm thử). */
    public void clearLocalBuckets() {
        localWindows.clear();
    }

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> createScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText(
                "local current = redis.call('INCR', KEYS[1]) "
                        + "if current == 1 then redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1])) end "
                        + "local ttl = redis.call('TTL', KEYS[1]) "
                        + "if ttl < 0 then redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1])); ttl = tonumber(ARGV[1]) end "
                        + "return {current, ttl}");
        return script;
    }

    public record RateLimitDecision(
            boolean allowed,
            long limit,
            long remaining,
            long retryAfterSeconds
    ) {
    }

    private record LocalWindow(long count, long expiresAtMillis) {
    }
}
