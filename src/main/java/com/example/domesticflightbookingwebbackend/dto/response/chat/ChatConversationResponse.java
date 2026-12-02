package com.example.domesticflightbookingwebbackend.dto.response.chat;

import java.time.LocalDateTime;

/** DTO trả ra API/WebSocket cho một phiên hội thoại hỗ trợ khách hàng. */
public record ChatConversationResponse(
        Long id,
        Long customerId,
        String customerName,
        String customerEmail,
        String customerPhone,
        String customerAvatarUrl,
        Long assignedStaffId,
        String assignedStaffName,
        String status,
        String lastMessagePreview,
        LocalDateTime lastMessageAt,
        Integer unreadCustomerCount,
        Integer unreadStaffCount,
        LocalDateTime assignedAt,
        LocalDateTime closedAt,
        ChatBookingSummaryResponse booking,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
