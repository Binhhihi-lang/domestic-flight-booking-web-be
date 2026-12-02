package com.example.domesticflightbookingwebbackend.dto.request.chat;

import com.example.domesticflightbookingwebbackend.entity.ChatMessageType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Payload gửi tin nhắn qua WebSocket STOMP (/app/chat.send) hoặc REST. */
public record SendChatMessageRequest(
        @NotNull(message = "conversation_id không được để trống")
        Long conversationId,
        ChatMessageType messageType,
        @Size(max = 2000, message = "Nội dung tin nhắn tối đa 2000 ký tự")
        String content,
        @Size(max = 500, message = "URL đính kèm tối đa 500 ký tự")
        String attachmentUrl,
        Long bookingId,
        @Size(max = 64)
        String clientTempId
) {
}
