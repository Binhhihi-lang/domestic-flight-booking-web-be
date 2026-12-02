package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.dto.request.chat.CreateConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.ReassignConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.SendChatMessageRequest;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatConversationResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatEventMessage;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatMessageResponse;
import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus;
import com.example.domesticflightbookingwebbackend.entity.ChatMessage;
import com.example.domesticflightbookingwebbackend.entity.ChatMessageType;
import com.example.domesticflightbookingwebbackend.entity.ChatSenderRole;
import com.example.domesticflightbookingwebbackend.entity.Role;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.mapper.ChatMapper;
import com.example.domesticflightbookingwebbackend.repository.BookingRepository;
import com.example.domesticflightbookingwebbackend.repository.ChatConversationRepository;
import com.example.domesticflightbookingwebbackend.repository.ChatMessageRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChatService — Hybrid Auto-Assign, Chống tranh chấp, Reassign, IDOR & XSS")
class ChatServiceTest {

    @Mock
    private ChatConversationRepository conversationRepository;
    @Mock
    private ChatMessageRepository messageRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private ChatPresenceService chatPresenceService;
    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private ChatMapper chatMapper;
    private ChatService chatService;

    private User customer;
    private User otherCustomer;
    private User staffA;
    private User staffB;
    private User admin;

    @BeforeEach
    void setUp() {
        chatMapper = Mappers.getMapper(ChatMapper.class);
        chatService = new ChatService(
                conversationRepository,
                messageRepository,
                userRepository,
                bookingRepository,
                chatMapper,
                chatPresenceService,
                messagingTemplate);

        customer = buildUser(100L, "Nguyễn Khách", "customer@test.com", "CUSTOMER");
        otherCustomer = buildUser(101L, "Trần Khách Khác", "other@test.com", "CUSTOMER");
        staffA = buildUser(200L, "Lê Nhân Viên A", "staffa@test.com", "STAFF");
        staffB = buildUser(201L, "Phạm Nhân Viên B", "staffb@test.com", "STAFF");
        admin = buildUser(300L, "Quản Trị Viên", "admin@test.com", "ADMIN");
    }

    @Test
    @DisplayName("Hybrid Auto-Assign: chọn nhân viên online có ít hội thoại OPEN nhất")
    void createOrGetActiveConversation_autoAssignsLeastBusyOnlineStaff() {
        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findFirstByCustomerIdAndStatusInAndIsDeletedFalseOrderByIdDesc(eq(100L), any()))
                .thenReturn(Optional.empty());
        when(chatPresenceService.getOnlineStaffIds()).thenReturn(Set.of(200L, 201L));
        when(userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("STAFF", "ADMIN")))
                .thenReturn(List.of(staffA, staffB));
        when(conversationRepository.countOpenConversationsByStaffIds(List.of(200L, 201L)))
                .thenReturn(List.of(
                        new Object[]{200L, 3L},
                        new Object[]{201L, 1L}));
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> {
            ChatConversation c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(50L);
            return m;
        });

        ChatConversationResponse resp = chatService.createOrGetActiveConversation(
                100L, new CreateConversationRequest(null, null));

        assertThat(resp.status()).isEqualTo("OPEN");
        assertThat(resp.assignedStaffId()).isEqualTo(201L);
        assertThat(resp.assignedStaffName()).isEqualTo("Phạm Nhân Viên B");
        verify(messagingTemplate).convertAndSend(eq(ChatService.QUEUE_TOPIC), any(ChatEventMessage.class));
    }

    @Test
    @DisplayName("Hybrid Auto-Assign: đưa vào hàng chờ WAITING khi không có nhân viên nào online")
    void createOrGetActiveConversation_setsWaitingWhenNoStaffOnline() {
        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findFirstByCustomerIdAndStatusInAndIsDeletedFalseOrderByIdDesc(eq(100L), any()))
                .thenReturn(Optional.empty());
        when(chatPresenceService.getOnlineStaffIds()).thenReturn(Set.of());
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> {
            ChatConversation c = inv.getArgument(0);
            c.setId(11L);
            return c;
        });
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(51L);
            return m;
        });

        ChatConversationResponse resp = chatService.createOrGetActiveConversation(
                100L, new CreateConversationRequest(null, null));

        assertThat(resp.status()).isEqualTo("WAITING");
        assertThat(resp.assignedStaffId()).isNull();
    }

    @Test
    @DisplayName("Chống tranh chấp: assignAtomically trả 0 phải ném lỗi 409 CONFLICT")
    void assignConversation_throwsConflict409WhenAlreadyAssigned() {
        ChatConversation waiting = buildConversation(12L, customer, null, ChatConversationStatus.WAITING);
        ChatConversation alreadyOwned = buildConversation(12L, customer, staffA, ChatConversationStatus.OPEN);

        when(userRepository.findWithRoleById(201L)).thenReturn(Optional.of(staffB));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(12L))
                .thenReturn(Optional.of(waiting))
                .thenReturn(Optional.of(alreadyOwned));
        when(conversationRepository.assignAtomically(eq(12L), eq(201L), any(LocalDateTime.class))).thenReturn(0);

        assertThatThrownBy(() -> chatService.assignConversation(12L, 201L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);
                    assertThat(appEx.getErrorCode().getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(appEx.getMessage()).contains("Lê Nhân Viên A");
                });
    }

    @Test
    @DisplayName("Trả hội thoại về hàng chờ (release): thành công với đúng nhân viên phụ trách")
    void releaseConversation_returnsToWaitingForAssignedStaff() {
        ChatConversation openConv = buildConversation(13L, customer, staffA, ChatConversationStatus.OPEN);

        when(userRepository.findWithRoleById(200L)).thenReturn(Optional.of(staffA));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(13L)).thenReturn(Optional.of(openConv));
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(60L);
            return m;
        });

        ChatConversationResponse resp = chatService.releaseConversation(13L, 200L, false);

        assertThat(resp.status()).isEqualTo("WAITING");
        assertThat(resp.assignedStaffId()).isNull();
        verify(messagingTemplate).convertAndSend(eq(ChatService.QUEUE_TOPIC), any(ChatEventMessage.class));
    }

    @Test
    @DisplayName("Trả hội thoại về hàng chờ (release): chặn nhân viên khác không phụ trách")
    void releaseConversation_throwsAccessDeniedForOtherStaff() {
        ChatConversation openConv = buildConversation(13L, customer, staffA, ChatConversationStatus.OPEN);

        when(userRepository.findWithRoleById(201L)).thenReturn(Optional.of(staffB));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(13L)).thenReturn(Optional.of(openConv));

        assertThatThrownBy(() -> chatService.releaseConversation(13L, 201L, false))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("Admin chuyển giao hội thoại (reassign): đổi nhân viên phụ trách và phát SYSTEM_NOTICE")
    void reassignConversation_transfersFromStaffAToStaffB() {
        ChatConversation openConv = buildConversation(14L, customer, staffA, ChatConversationStatus.OPEN);

        when(userRepository.findWithRoleById(300L)).thenReturn(Optional.of(admin));
        when(userRepository.findWithRoleById(201L)).thenReturn(Optional.of(staffB));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(14L)).thenReturn(Optional.of(openConv));
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(70L);
            return m;
        });

        ChatConversationResponse resp = chatService.reassignConversation(
                14L, 300L, new ReassignConversationRequest(201L));

        assertThat(resp.status()).isEqualTo("OPEN");
        assertThat(resp.assignedStaffId()).isEqualTo(201L);
        assertThat(resp.assignedStaffName()).isEqualTo("Phạm Nhân Viên B");

        ArgumentCaptor<ChatMessage> msgCaptor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messageRepository).save(msgCaptor.capture());
        assertThat(msgCaptor.getValue().getMessageType()).isEqualTo(ChatMessageType.SYSTEM_NOTICE);
        assertThat(msgCaptor.getValue().getContent()).contains("Phạm Nhân Viên B");
    }

    @Test
    @DisplayName("Chống IDOR: khách hàng khác không được xem hội thoại không phải của mình")
    void getConversationDetail_blocksIdorForOtherCustomer() {
        ChatConversation conv = buildConversation(15L, customer, staffA, ChatConversationStatus.OPEN);
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(15L)).thenReturn(Optional.of(conv));

        assertThatThrownBy(() -> chatService.getConversationDetail(15L, otherCustomer.getId(), false))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("Chống XSS: lọc toàn bộ thẻ HTML/script trong tin nhắn bằng jsoup trước khi lưu")
    void sendMessage_sanitizesXssHtmlTags() {
        ChatConversation conv = buildConversation(16L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(16L)).thenReturn(Optional.of(conv));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(80L);
            return m;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        SendChatMessageRequest req = new SendChatMessageRequest(
                16L,
                ChatMessageType.TEXT,
                "<script>alert('xss')</script>Xin chào <b>nhân viên</b>",
                null,
                null,
                "tmp-1");

        ChatMessageResponse resp = chatService.sendMessage(100L, false, req);

        assertThat(resp.content()).isEqualTo("Xin chào nhân viên");
        assertThat(resp.content()).doesNotContain("<script>", "<b>");
        assertThat(resp.clientTempId()).isEqualTo("tmp-1");
    }

    @Test
    @DisplayName("Chặn gửi tin chéo: nhân viên B không được trả lời hội thoại do nhân viên A phụ trách")
    void sendMessage_blocksOtherStaffFromReplyingToAssignedConversation() {
        ChatConversation conv = buildConversation(17L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(201L)).thenReturn(Optional.of(staffB));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(17L)).thenReturn(Optional.of(conv));

        SendChatMessageRequest req = new SendChatMessageRequest(
                17L, ChatMessageType.TEXT, "Tôi hỗ trợ bạn", null, null, null);

        assertThatThrownBy(() -> chatService.sendMessage(201L, true, req))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("Đánh dấu đã xem (markAsRead): reset bộ đếm chưa đọc và broadcast READ_RECEIPT")
    void markAsRead_resetsUnreadCountAndBroadcastsReadReceipt() {
        ChatConversation conv = buildConversation(18L, customer, staffA, ChatConversationStatus.OPEN);
        conv.setUnreadCustomerCount(4);

        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(18L)).thenReturn(Optional.of(conv));
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.markAsRead(18L, 100L, false);

        assertThat(conv.getUnreadCustomerCount()).isZero();
        verify(messageRepository).markMessagesRead(
                eq(18L), eq(List.of(ChatSenderRole.STAFF, ChatSenderRole.ADMIN)), any(LocalDateTime.class));
        verify(messagingTemplate).convertAndSend(eq("/topic/chat/conversations/18"), any(ChatEventMessage.class));
        verify(messagingTemplate).convertAndSend(eq(ChatService.QUEUE_TOPIC), any(ChatEventMessage.class));
    }

    private User buildUser(Long id, String fullName, String email, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setRole(role);
        user.setIsActive(true);
        user.setIsDeleted(false);
        return user;
    }

    private ChatConversation buildConversation(
            Long id, User cust, User assignedStaff, ChatConversationStatus status) {
        ChatConversation c = new ChatConversation();
        c.setId(id);
        c.setCustomer(cust);
        c.setAssignedStaff(assignedStaff);
        c.setStatus(status);
        c.setIsDeleted(false);
        c.setUnreadCustomerCount(0);
        c.setUnreadStaffCount(0);
        c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        return c;
    }
}
