package com.example.domesticflightbookingwebbackend.dto.response.rbac;

import java.time.LocalDateTime;

public record RbacAuditLogResponse(Long id, Long actorId, String actorEmail, String action,
                                   String targetType, Long targetId, String detail,
                                   LocalDateTime createdAt) {
}
