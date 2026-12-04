package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatPresenceResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Theo dõi tập nhân viên hỗ trợ (STAFF/ADMIN) đang trực tuyến để phục vụ Hybrid Auto-Routing
 * và hiển thị trạng thái trực tuyến cho khách hàng.
 *
 * <p>Đồng bộ hóa với Redis thông qua key {@code chat:online:staff:{userId}} (TTL 5 phút)
 * và tự động fallback an toàn về bộ nhớ cục bộ nếu Redis tạm thời không khả dụng.
 */
@Slf4j
@Service
public class ChatPresenceService {

    public static final String REDIS_KEY_PREFIX = "chat:online:staff:";
    public static final Duration PRESENCE_TTL = Duration.ofMinutes(5);

    private final ConcurrentHashMap<Long, Set<String>> staffSessions = new ConcurrentHashMap<>();
    private final StringRedisTemplate redisTemplate;

    public ChatPresenceService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
    }

    public void markStaffConnected(Long staffId, String sessionId) {
        if (staffId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        staffSessions.computeIfAbsent(staffId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        refreshStaffPresence(staffId);
    }

    public void refreshStaffPresence(Long staffId) {
        if (staffId == null || redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(REDIS_KEY_PREFIX + staffId, "1", PRESENCE_TTL);
        } catch (Exception ex) {
            log.warn("Không thể cập nhật trạng thái online Redis cho staff {}: {}", staffId, ex.getMessage());
        }
    }

    public void markStaffDisconnected(Long staffId, String sessionId) {
        if (staffId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        staffSessions.computeIfPresent(staffId, (k, sessions) -> {
            sessions.remove(sessionId);
            return sessions.isEmpty() ? null : sessions;
        });

        if (!staffSessions.containsKey(staffId) && redisTemplate != null) {
            try {
                redisTemplate.delete(REDIS_KEY_PREFIX + staffId);
            } catch (Exception ex) {
                log.warn("Không thể xóa trạng thái online Redis cho staff {}: {}", staffId, ex.getMessage());
            }
        }
    }

    public Set<Long> getOnlineStaffIds() {
        Set<Long> onlineIds = new HashSet<>(staffSessions.keySet());
        if (redisTemplate != null) {
            try {
                Set<String> keys = redisTemplate.keys(REDIS_KEY_PREFIX + "*");
                if (keys != null) {
                    for (String key : keys) {
                        if (key != null && key.startsWith(REDIS_KEY_PREFIX)) {
                            String suffix = key.substring(REDIS_KEY_PREFIX.length());
                            try {
                                onlineIds.add(Long.valueOf(suffix));
                            } catch (NumberFormatException ignored) {
                                // Bỏ qua key không đúng định dạng ID
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Không thể đọc danh sách nhân viên online từ Redis, dùng bộ nhớ cục bộ: {}", ex.getMessage());
            }
        }
        return Collections.unmodifiableSet(onlineIds);
    }

    public boolean isStaffOnline(Long staffId) {
        if (staffId == null) {
            return false;
        }
        if (staffSessions.containsKey(staffId)) {
            return true;
        }
        if (redisTemplate != null) {
            try {
                return Boolean.TRUE.equals(redisTemplate.hasKey(REDIS_KEY_PREFIX + staffId));
            } catch (Exception ex) {
                log.warn("Không thể kiểm tra trạng thái online Redis cho staff {}: {}", staffId, ex.getMessage());
            }
        }
        return false;
    }

    public int countOnlineStaff() {
        return getOnlineStaffIds().size();
    }

    public ChatPresenceResponse getPresenceSnapshot() {
        return ChatPresenceResponse.of(countOnlineStaff());
    }
}
