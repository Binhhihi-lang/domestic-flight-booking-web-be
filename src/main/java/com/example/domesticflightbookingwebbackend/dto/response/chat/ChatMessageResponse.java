package com.example.domesticflightbookingwebbackend.dto.response.chat;

import java.time.LocalDateTime;

/** DTO trả ra API/WebSocket cho một tin nhắn chat. */
public record ChatMessageResponse(
        Long id,
        Long conversationId,
        Long senderId,
        String senderName,
        String senderRole,
        String messageType,
        String content,
        String attachmentUrl,
        ChatReplyPreviewResponse replyTo,
        ChatBookingSummaryResponse booking,
        Boolean isRead,
        LocalDateTime readAt,
        String clientTempId,
        LocalDateTime createdAt
) {
}
