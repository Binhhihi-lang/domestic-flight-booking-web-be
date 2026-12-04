package com.example.domesticflightbookingwebbackend.config;

import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.repository.ChatConversationRepository;
import com.example.domesticflightbookingwebbackend.service.ChatPresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chặn & xác thực các frame STOMP đi vào broker:
 * <ul>
 *   <li>{@code CONNECT}: xác thực Slim JWT qua {@link CustomJwtDecoder} (gồm check Redis blacklist)
 *       và nạp quyền từ Redis {@code CachedAuthorities} qua {@link CustomJwtAuthenticationConverter}.</li>
 *   <li>{@code SUBSCRIBE}: chống IDOR — chặn khách subscribe kênh hàng chờ của nhân viên hoặc
 *       kênh hội thoại của khách khác.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String QUEUE_TOPIC = "/topic/chat/queue";
    private static final Pattern CONVERSATION_TOPIC_PATTERN =
            Pattern.compile("^/topic/chat/conversations/(\\d+)$");

    private final CustomJwtDecoder customJwtDecoder;
    private final CustomJwtAuthenticationConverter jwtAuthenticationConverter;
    private final ChatConversationRepository conversationRepository;
    private final ChatPresenceService chatPresenceService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command)) {
            authenticateConnect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            authorizeSubscribe(accessor);
        } else if (StompCommand.DISCONNECT.equals(command)) {
            handleDisconnect(accessor);
        }

        return message;
    }

    private void authenticateConnect(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader == null || authHeader.isBlank()) {
            authHeader = accessor.getFirstNativeHeader("authorization");
        }
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            throw new AccessDeniedException("Thiếu Authorization Bearer token khi kết nối WebSocket");
        }

        String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();
        Jwt jwt = customJwtDecoder.decode(rawToken);
        AbstractAuthenticationToken authentication = jwtAuthenticationConverter.convert(jwt);
        if (authentication == null) {
            throw new AccessDeniedException("Không thể xác thực phiên WebSocket");
        }

        accessor.setUser(authentication);

        if (hasAuthority(authentication, "CHAT_SUPPORT_REPLY")) {
            Long userId = parseUserId(authentication);
            chatPresenceService.markStaffConnected(userId, accessor.getSessionId());
        }
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (!(principal instanceof Authentication authentication) || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Chưa xác thực phiên WebSocket");
        }

        String destination = accessor.getDestination();
        if (destination == null || destination.isBlank()) {
            return;
        }

        if (QUEUE_TOPIC.equals(destination)) {
            if (!hasAuthority(authentication, "CHAT_SUPPORT_READ")) {
                throw new AccessDeniedException("Không có quyền theo dõi hàng chờ hỗ trợ");
            }
            return;
        }

        Matcher matcher = CONVERSATION_TOPIC_PATTERN.matcher(destination);
        if (matcher.matches()) {
            Long conversationId = Long.valueOf(matcher.group(1));
            if (hasAuthority(authentication, "CHAT_SUPPORT_READ")) {
                return;
            }

            Long currentUserId = parseUserId(authentication);
            Optional<ChatConversation> convOpt = conversationRepository.findDetailByIdAndIsDeletedFalse(conversationId);
            if (convOpt.isEmpty() || !convOpt.get().getCustomer().getId().equals(currentUserId)) {
                throw new AccessDeniedException("Bạn không có quyền truy cập hội thoại này");
            }
        }
    }

    private void handleDisconnect(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (principal instanceof Authentication authentication && hasAuthority(authentication, "CHAT_SUPPORT_REPLY")) {
            Long userId = parseUserId(authentication);
            chatPresenceService.markStaffDisconnected(userId, accessor.getSessionId());
        }
    }

    private boolean hasAuthority(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> authority.equals(a.getAuthority()));
    }

    private Long parseUserId(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (NumberFormatException e) {
            throw new AccessDeniedException("Định danh người dùng không hợp lệ");
        }
    }
}
