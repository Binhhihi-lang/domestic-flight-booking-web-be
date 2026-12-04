package com.example.domesticflightbookingwebbackend.dto.request.chat;

import jakarta.validation.constraints.NotNull;

/** Payload STOMP {@code /app/chat.read} đánh dấu đã xem tin nhắn trong hội thoại. */
public record ChatReadRequest(
        @NotNull(message = "Thiếu mã cuộc hội thoại")
        Long conversationId,
        Long lastReadMessageId
) {
}
