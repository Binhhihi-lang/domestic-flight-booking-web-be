package com.example.domesticflightbookingwebbackend.dto.response.chat;

/** Thông tin nhân viên hỗ trợ kèm trạng thái trực tuyến và số hội thoại đang xử lý. */
public record ChatAgentResponse(
        Long id,
        String fullName,
        String email,
        String avatarUrl,
        String role,
        Boolean isOnline,
        boolean online,
        long openConversationCount,
        long activeConversationCount
) {
}
