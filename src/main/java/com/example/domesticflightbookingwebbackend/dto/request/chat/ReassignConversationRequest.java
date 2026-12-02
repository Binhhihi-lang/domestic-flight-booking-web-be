package com.example.domesticflightbookingwebbackend.dto.request.chat;

import jakarta.validation.constraints.NotNull;

/** Payload {@code POST /api/chat/conversations/{id}/reassign} dành cho ADMIN chuyển giao hội thoại. */
public record ReassignConversationRequest(
        @NotNull(message = "Vui lòng chọn nhân viên tiếp nhận")
        Long targetStaffId
) {
}
