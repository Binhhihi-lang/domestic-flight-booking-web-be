package com.example.domesticflightbookingwebbackend.service;

import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Theo dõi tập nhân viên hỗ trợ (STAFF/ADMIN) đang trực tuyến để phục vụ Hybrid Auto-Routing.
 *
 * <p>Phase 1 giữ tập kết nối theo session trong bộ nhớ; Phase 3 sẽ đồng bộ hóa đầy đủ
 * với Redis + sự kiện STOMP connect/disconnect và phát {@code /topic/chat/presence}.
 */
@Service
public class ChatPresenceService {

    private final ConcurrentHashMap<Long, Set<String>> staffSessions = new ConcurrentHashMap<>();

    public void markStaffConnected(Long staffId, String sessionId) {
        if (staffId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        staffSessions.computeIfAbsent(staffId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
    }

    public void markStaffDisconnected(Long staffId, String sessionId) {
        if (staffId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        staffSessions.computeIfPresent(staffId, (k, sessions) -> {
            sessions.remove(sessionId);
            return sessions.isEmpty() ? null : sessions;
        });
    }

    public Set<Long> getOnlineStaffIds() {
        return Collections.unmodifiableSet(staffSessions.keySet());
    }

    public boolean isStaffOnline(Long staffId) {
        return staffId != null && staffSessions.containsKey(staffId);
    }

    public int countOnlineStaff() {
        return staffSessions.size();
    }
}
