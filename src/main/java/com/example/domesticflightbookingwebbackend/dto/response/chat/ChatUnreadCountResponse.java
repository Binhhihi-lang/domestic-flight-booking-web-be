package com.example.domesticflightbookingwebbackend.dto.response.chat;

/** Số tin nhắn chưa đọc (khách hàng / nhân viên) và số hội thoại đang chờ tiếp nhận. */
public record ChatUnreadCountResponse(
        long unreadCount,
        long waitingCount
) {
}
