package com.example.domesticflightbookingwebbackend.config;

import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatPresenceResponse;
import com.example.domesticflightbookingwebbackend.service.ChatPresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

/**
 * Lắng nghe vòng đời phiên WebSocket STOMP để cập nhật trạng thái trực tuyến của nhân viên hỗ trợ
 * và phát {@link ChatPresenceResponse} tới {@code /topic/chat/presence}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketEventListener {

    public static final String PRESENCE_TOPIC = "/topic/chat/presence";

    private final ChatPresenceService chatPresenceService;
    private final SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        if (principal instanceof Authentication authentication && hasSupportReplyAuthority(authentication)) {
            Long staffId = parseUserId(authentication);
            if (staffId != null) {
                chatPresenceService.markStaffConnected(staffId, accessor.getSessionId());
                broadcastPresence();
            }
        }
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        if (principal instanceof Authentication authentication && hasSupportReplyAuthority(authentication)) {
            Long staffId = parseUserId(authentication);
            if (staffId != null) {
                chatPresenceService.markStaffDisconnected(staffId, accessor.getSessionId());
                broadcastPresence();
            }
        }
    }

    private void broadcastPresence() {
        ChatPresenceResponse snapshot = chatPresenceService.getPresenceSnapshot();
        messagingTemplate.convertAndSend(PRESENCE_TOPIC, snapshot);
    }

    private boolean hasSupportReplyAuthority(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "CHAT_SUPPORT_REPLY".equals(a.getAuthority()));
    }

    private Long parseUserId(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (NumberFormatException ex) {
            log.warn("Không thể phân tích userId từ WebSocket Principal: {}", authentication.getName());
            return null;
        }
    }
}
