package com.example.domesticflightbookingwebbackend.dto.request.chat;

import jakarta.validation.constraints.NotNull;

/** Payload STOMP {@code /app/chat.typing} báo trạng thái đang nhập tin nhắn. */
public record ChatTypingRequest(
        @NotNull(message = "Thiếu mã cuộc hội thoại")
        Long conversationId,
        Boolean isTyping
) {
}
