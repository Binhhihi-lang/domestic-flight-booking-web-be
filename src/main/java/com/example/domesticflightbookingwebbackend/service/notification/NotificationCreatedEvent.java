package com.example.domesticflightbookingwebbackend.service.notification;

import com.example.domesticflightbookingwebbackend.entity.NotificationType;

/**
 * Phát sau khi một thông báo in-app MỚI được lưu thành công.
 *
 * <p>Listener gửi mail lắng nghe sự kiện này ở pha AFTER_COMMIT: giao dịch rollback
 * thì không có thư nào được gửi, và thời điểm phát đã qua bước chống trùng
 * {@code dedupe_key} nên không sinh email lặp.
 */
public record NotificationCreatedEvent(
        Long userId,
        NotificationType type,
        String title,
        String body,
        String linkUrl
) {
}
