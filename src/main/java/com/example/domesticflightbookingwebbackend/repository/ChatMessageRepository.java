package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.ChatMessage;
import com.example.domesticflightbookingwebbackend.entity.ChatSenderRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = {"sender", "booking"})
    Page<ChatMessage> findByConversationIdAndIsDeletedFalseOrderByIdDesc(Long conversationId, Pageable pageable);

    /** Lấy các tin nhắn mới hơn {@code afterId} để đồng bộ tin nhắn bị lỡ sau khi reconnect WebSocket. */
    @EntityGraph(attributePaths = {"sender", "booking"})
    List<ChatMessage> findByConversationIdAndIdGreaterThanAndIsDeletedFalseOrderByIdAsc(
            Long conversationId, Long afterId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ChatMessage m
            SET m.isRead = true, m.readAt = :readAt
            WHERE m.conversation.id = :conversationId
              AND m.senderRole IN :senderRoles
              AND m.isRead = false
              AND m.isDeleted = false
            """)
    int markMessagesRead(
            @Param("conversationId") Long conversationId,
            @Param("senderRoles") Collection<ChatSenderRole> senderRoles,
            @Param("readAt") LocalDateTime readAt);
}
