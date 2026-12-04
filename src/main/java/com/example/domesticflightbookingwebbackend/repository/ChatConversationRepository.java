package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatConversationRepository
        extends JpaRepository<ChatConversation, Long>, JpaSpecificationExecutor<ChatConversation> {

    @EntityGraph(attributePaths = {"customer", "assignedStaff", "booking"})
    Optional<ChatConversation> findDetailByIdAndIsDeletedFalse(Long id);

    @EntityGraph(attributePaths = {"customer", "assignedStaff", "booking"})
    Optional<ChatConversation> findFirstByCustomerIdAndStatusInAndIsDeletedFalseOrderByIdDesc(
            Long customerId, Collection<ChatConversationStatus> statuses);

    @EntityGraph(attributePaths = {"customer", "assignedStaff", "booking"})
    Page<ChatConversation> findByCustomerIdAndIsDeletedFalseOrderByLastMessageAtDescIdDesc(
            Long customerId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"customer", "assignedStaff", "booking"})
    Page<ChatConversation> findAll(Specification<ChatConversation> spec, Pageable pageable);

    /**
     * Tiếp nhận hội thoại nguyên tử chống race condition:
     * chỉ cập nhật thành công khi hội thoại còn ở trạng thái WAITING và chưa có nhân viên phụ trách.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ChatConversation c
            SET c.assignedStaff.id = :staffId,
                c.status = com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus.OPEN,
                c.assignedAt = :now,
                c.version = c.version + 1,
                c.updatedAt = :now
            WHERE c.id = :conversationId
              AND c.status = com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus.WAITING
              AND c.assignedStaff IS NULL
              AND c.isDeleted = false
            """)
    int assignAtomically(
            @Param("conversationId") Long conversationId,
            @Param("staffId") Long staffId,
            @Param("now") LocalDateTime now);

    /** Đếm số hội thoại đang OPEN của từng nhân viên trong danh sách ứng viên (phục vụ Hybrid Auto-Assign). */
    @Query("""
            SELECT c.assignedStaff.id, COUNT(c)
            FROM ChatConversation c
            WHERE c.assignedStaff.id IN :staffIds
              AND c.status = com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus.OPEN
              AND c.isDeleted = false
            GROUP BY c.assignedStaff.id
            """)
    List<Object[]> countOpenConversationsByStaffIds(@Param("staffIds") Collection<Long> staffIds);

    long countByStatusAndIsDeletedFalse(ChatConversationStatus status);

    @Query("""
            SELECT COALESCE(SUM(c.unreadCustomerCount), 0)
            FROM ChatConversation c
            WHERE c.customer.id = :customerId
              AND c.isDeleted = false
            """)
    long sumUnreadForCustomer(@Param("customerId") Long customerId);

    @Query("""
            SELECT COALESCE(SUM(c.unreadStaffCount), 0)
            FROM ChatConversation c
            WHERE c.assignedStaff.id = :staffId
              AND c.status = com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus.OPEN
              AND c.isDeleted = false
            """)
    long sumUnreadForStaff(@Param("staffId") Long staffId);
}
