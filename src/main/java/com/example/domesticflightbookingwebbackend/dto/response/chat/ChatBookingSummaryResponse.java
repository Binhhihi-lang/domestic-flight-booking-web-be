package com.example.domesticflightbookingwebbackend.dto.response.chat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Thông tin tóm tắt đơn đặt vé đính kèm trong hội thoại hoặc thẻ BOOKING_CARD. */
public record ChatBookingSummaryResponse(
        Long id,
        String bookingCode,
        String orderCode,
        String status,
        String tripType,
        BigDecimal totalAmount,
        String currency,
        LocalDateTime createdAt
) {
}
