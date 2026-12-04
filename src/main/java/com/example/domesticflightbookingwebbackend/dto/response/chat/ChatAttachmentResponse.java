package com.example.domesticflightbookingwebbackend.dto.response.chat;

/** Kết quả tải ảnh đính kèm trong khung chat realtime. */
public record ChatAttachmentResponse(
        String attachmentUrl,
        String fileName,
        String contentType,
        long size
) {
}
