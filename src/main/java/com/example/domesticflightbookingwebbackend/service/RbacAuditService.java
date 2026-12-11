package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.entity.RbacAuditLog;
import com.example.domesticflightbookingwebbackend.repository.RbacAuditLogRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import com.example.domesticflightbookingwebbackend.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Ghi nhật ký mọi thay đổi phân quyền (ai, làm gì, lên đối tượng nào, lúc nào). */
@Slf4j
@Service
@RequiredArgsConstructor
public class RbacAuditService {

    public static final String TARGET_ROLE = "ROLE";
    public static final String TARGET_PERMISSION = "PERMISSION";
    public static final String TARGET_USER = "USER";

    private final RbacAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    /** Ghi trong cùng transaction của nghiệp vụ — rollback thì log cũng rollback. */
    public void log(String action, String targetType, Long targetId, String detail) {
        RbacAuditLog entry = new RbacAuditLog();
        SecurityUtils.currentJwt().ifPresent(jwt -> {
            try {
                Long actorId = Long.valueOf(jwt.getSubject());
                entry.setActorId(actorId);
                userRepository.findById(actorId).ifPresent(u -> entry.setActorEmail(u.getEmail()));
            } catch (NumberFormatException ex) {
                log.debug("Subject token không phải user id: {}", jwt.getSubject());
            }
        });
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetail(detail);
        auditLogRepository.save(entry);
    }
}
