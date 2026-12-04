package com.example.domesticflightbookingwebbackend.dto.request.chat;

import jakarta.validation.constraints.Size;

/** Yêu cầu tạo hoặc mở lại hội thoại hỗ trợ đang hoạt động của khách hàng. */
public record CreateConversationRequest(
        Long bookingId,
        @Size(max = 2000, message = "Tin nhắn mở đầu tối đa 2000 ký tự")
        String initialMessage
) {
}
