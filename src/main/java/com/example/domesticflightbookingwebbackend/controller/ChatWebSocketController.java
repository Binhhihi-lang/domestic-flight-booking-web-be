package com.example.domesticflightbookingwebbackend.controller;

import com.example.domesticflightbookingwebbackend.dto.request.chat.ChatReadRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.ChatTypingRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.SendChatMessageRequest;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * STOMP WebSocket Controller xử lý các sự kiện chat realtime đi vào prefix {@code /app/**}.
 */
@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final ChatService chatService;

    @MessageMapping("/chat.send")
    public void handleSendMessage(@Valid @Payload SendChatMessageRequest request, Principal principal) {
        Authentication auth = requireAuthentication(principal);
        Long senderId = Long.valueOf(auth.getName());
        boolean isSupport = hasAuthority(auth, "CHAT_SUPPORT_REPLY");
        chatService.sendMessage(senderId, isSupport, request);
    }

    @MessageMapping("/chat.typing")
    public void handleTyping(@Valid @Payload ChatTypingRequest request, Principal principal) {
        Authentication auth = requireAuthentication(principal);
        Long senderId = Long.valueOf(auth.getName());
        boolean isSupport = hasAuthority(auth, "CHAT_SUPPORT_READ");
        chatService.sendTyping(senderId, isSupport, request);
    }

    @MessageMapping("/chat.read")
    public void handleRead(@Valid @Payload ChatReadRequest request, Principal principal) {
        Authentication auth = requireAuthentication(principal);
        Long readerId = Long.valueOf(auth.getName());
        boolean isSupport = hasAuthority(auth, "CHAT_SUPPORT_READ");
        chatService.markAsRead(request.conversationId(), readerId, isSupport);
    }

    private Authentication requireAuthentication(Principal principal) {
        if (principal instanceof Authentication auth && auth.isAuthenticated()) {
            return auth;
        }
        throw new AppException(ErrorCode.UNAUTHENTICATED);
    }

    private boolean hasAuthority(Authentication auth, String authority) {
        return auth.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
