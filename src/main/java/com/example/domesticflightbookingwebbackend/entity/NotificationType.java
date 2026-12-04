package com.example.domesticflightbookingwebbackend.entity;

/**
 * Các loại sự kiện thông báo in-app (V18, V20, V29).
 */
public enum NotificationType {
    FLIGHT_SCHEDULE_CHANGED,
    FLIGHT_DELAYED,
    FLIGHT_CANCELLED,
    BOOKING_PAYMENT_EXPIRING,
    BOOKING_EXPIRED,
    BOOKING_CONFIRMED,
    BOOKING_CANCELLED,
    ETICKET_ISSUED,
    VOUCHER_ASSIGNED,
    VOUCHER_EXPIRING,
    CHAT_MESSAGE,
    CHAT_CONVERSATION_ASSIGNED
}
