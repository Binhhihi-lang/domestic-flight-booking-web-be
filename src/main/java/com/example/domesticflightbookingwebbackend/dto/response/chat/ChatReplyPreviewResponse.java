package com.example.domesticflightbookingwebbackend.dto.response.chat;

/** Nội dung gọn hiển thị khi một tin nhắn trả lời tin nhắn khác. */
public record ChatReplyPreviewResponse(
        Long id,
        String senderName,
        String senderRole,
        String messageType,
        String content,
        String attachmentUrl
) {
}
