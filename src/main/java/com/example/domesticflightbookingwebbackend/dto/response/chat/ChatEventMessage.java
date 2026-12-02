package com.example.domesticflightbookingwebbackend.dto.response.chat;

import java.time.LocalDateTime;

/**
 * Sự kiện chuẩn phát qua WebSocket STOMP tới {@code /topic/chat/conversations/{id}}
 * hoặc {@code /topic/chat/queue}.
 */
public record ChatEventMessage(
        String eventType,
        Long conversationId,
        ChatConversationResponse conversation,
        ChatMessageResponse message,
        Long actorId,
        String actorName,
        String actorRole,
        Boolean isTyping,
        LocalDateTime occurredAt
) {
    public static ChatEventMessage messageNew(ChatConversationResponse conversation, ChatMessageResponse message) {
        return new ChatEventMessage(
                "MESSAGE_NEW",
                conversation.id(),
                conversation,
                message,
                message.senderId(),
                message.senderName(),
                message.senderRole(),
                null,
                LocalDateTime.now());
    }

    public static ChatEventMessage conversationEvent(
            String eventType, ChatConversationResponse conversation, Long actorId, String actorName, String actorRole) {
        return new ChatEventMessage(
                eventType,
                conversation.id(),
                conversation,
                null,
                actorId,
                actorName,
                actorRole,
                null,
                LocalDateTime.now());
    }

    public static ChatEventMessage typing(
            Long conversationId, Long actorId, String actorName, String actorRole, boolean isTyping) {
        return new ChatEventMessage(
                "TYPING",
                conversationId,
                null,
                null,
                actorId,
                actorName,
                actorRole,
                isTyping,
                LocalDateTime.now());
    }

    public static ChatEventMessage readReceipt(
            Long conversationId, Long actorId, String actorName, String actorRole) {
        return new ChatEventMessage(
                "READ_RECEIPT",
                conversationId,
                null,
                null,
                actorId,
                actorName,
                actorRole,
                null,
                LocalDateTime.now());
    }
}
