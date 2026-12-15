package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.RbacAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RbacAuditLogRepository
        extends JpaRepository<RbacAuditLog, Long>, JpaSpecificationExecutor<RbacAuditLog> {
}
