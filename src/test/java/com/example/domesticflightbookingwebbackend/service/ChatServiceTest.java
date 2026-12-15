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
import com.example.domesticflightbookingwebbackend.entity.NotificationType;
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
import static org.mockito.Mockito.never;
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
    @Mock
    private NotificationService notificationService;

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
                messagingTemplate,
                notificationService);

        customer = buildUser(100L, "Nguyễn Khách", "customer@test.com", "CUSTOMER");
        otherCustomer = buildUser(101L, "Trần Khách Khác", "other@test.com", "CUSTOMER");
        staffA = buildUser(200L, "Lê Nhân Viên A", "staffa@test.com", "STAFF");
        staffB = buildUser(201L, "Phạm Nhân Viên B", "staffb@test.com", "STAFF");
        admin = buildUser(300L, "Quản Trị Viên", "admin@test.com", "ADMIN");
    }

    @Test
    @DisplayName("Hybrid Auto-Assign: chọn nhân viên online có ít hội thoại OPEN nhất")
    void createOrGetActiveConversation_coNhanVienOnline_tuDongGanNhanVienItViecNhat() {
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
    void createOrGetActiveConversation_khongCoNhanVienOnline_duaVaoHangChoWaiting() {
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
    void assignConversation_hoiThoaiDaDuocGanTruoc_nemConflict409() {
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
    void releaseConversation_dungNhanVienPhuTrach_traVeHangChoWaiting() {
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
    void releaseConversation_nhanVienKhacKhongPhuTrach_nemAccessDenied() {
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
    void reassignConversation_adminChuyenGiao_doiNhanVienVaPhatSystemNotice() {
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

        verify(notificationService).notify(
                eq(201L),
                eq(NotificationType.CHAT_CONVERSATION_ASSIGNED),
                eq("Bạn được chuyển tiếp cuộc hội thoại hỗ trợ"),
                eq("Quản Trị Viên đã chuyển tiếp hội thoại của khách hàng Nguyễn Khách cho bạn."),
                eq("/admin/support-chat?conversationId=14"),
                eq("chat:reassign:14:msg:70"));
    }

    @Test
    @DisplayName("Admin tự nhận hội thoại qua reassign: không tự gửi thông báo cho chính mình")
    void reassignConversation_adminTuNhanHoiThoai_khongTuGuiThongBao() {
        ChatConversation waitingConv = buildConversation(25L, customer, null, ChatConversationStatus.WAITING);

        when(userRepository.findWithRoleById(300L)).thenReturn(Optional.of(admin));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(25L)).thenReturn(Optional.of(waitingConv));
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(75L);
            return m;
        });

        chatService.reassignConversation(25L, 300L, new ReassignConversationRequest(300L));

        verify(notificationService, never()).notify(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Thông báo chat: khách gửi tin trong hội thoại đã gán -> báo Staff phụ trách và Admin (không trùng)")
    void sendMessage_khachGuiTinHoiThoaiDaGan_thongBaoStaffVaAdmin() {
        ChatConversation conv = buildConversation(21L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(21L)).thenReturn(Optional.of(conv));
        when(userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("ADMIN")))
                .thenReturn(List.of(admin));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(101L);
            return m;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.sendMessage(
                100L,
                false,
                new SendChatMessageRequest(21L, ChatMessageType.TEXT, "Tôi cần hỗ trợ đổi chuyến bay", null, null, null));

        verify(notificationService).notify(
                eq(200L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Tin nhắn mới từ Nguyễn Khách"),
                eq("Tôi cần hỗ trợ đổi chuyến bay"),
                eq("/admin/support-chat?conversationId=21"),
                eq("chat:msg:101"));
        verify(notificationService).notify(
                eq(300L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Tin nhắn mới từ Nguyễn Khách"),
                eq("Tôi cần hỗ trợ đổi chuyến bay"),
                eq("/admin/support-chat?conversationId=21"),
                eq("chat:msg:101"));
        verify(notificationService, never()).notify(eq(100L), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Thông báo chat: khách gửi tin trong hội thoại WAITING -> báo toàn bộ STAFF & ADMIN hoạt động")
    void sendMessage_khachGuiTinHoiThoaiWaiting_thongBaoToanBoSupport() {
        ChatConversation conv = buildConversation(22L, customer, null, ChatConversationStatus.WAITING);
        when(userRepository.findWithRoleById(100L)).thenReturn(Optional.of(customer));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(22L)).thenReturn(Optional.of(conv));
        when(userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("STAFF", "ADMIN")))
                .thenReturn(List.of(staffA, staffB, admin));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(102L);
            return m;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.sendMessage(
                100L,
                false,
                new SendChatMessageRequest(22L, ChatMessageType.TEXT, "Có ai hỗ trợ không ạ?", null, null, null));

        verify(notificationService).notify(
                eq(200L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Tin nhắn mới từ Nguyễn Khách"),
                eq("Có ai hỗ trợ không ạ?"),
                eq("/admin/support-chat?conversationId=22"),
                eq("chat:msg:102"));
        verify(notificationService).notify(
                eq(201L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Tin nhắn mới từ Nguyễn Khách"),
                eq("Có ai hỗ trợ không ạ?"),
                eq("/admin/support-chat?conversationId=22"),
                eq("chat:msg:102"));
        verify(notificationService).notify(
                eq(300L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Tin nhắn mới từ Nguyễn Khách"),
                eq("Có ai hỗ trợ không ạ?"),
                eq("/admin/support-chat?conversationId=22"),
                eq("chat:msg:102"));
    }

    @Test
    @DisplayName("Thông báo chat: Admin trả lời hội thoại -> gửi thông báo CHAT_MESSAGE cho khách hàng")
    void sendMessage_adminTraLoi_guiThongBaoChoKhachHang() {
        ChatConversation conv = buildConversation(23L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(300L)).thenReturn(Optional.of(admin));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(23L)).thenReturn(Optional.of(conv));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(103L);
            return m;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.sendMessage(
                300L,
                true,
                new SendChatMessageRequest(23L, ChatMessageType.TEXT, "Admin đã kiểm tra đơn giúp bạn", null, null, null));

        verify(notificationService).notify(
                eq(100L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Quản trị viên Quản Trị Viên đã trả lời tin nhắn"),
                eq("Admin đã kiểm tra đơn giúp bạn"),
                eq("/?openChat=1&conversationId=23"),
                eq("chat:msg:103"));
        verify(notificationService, never()).notify(eq(300L), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Thông báo chat: Staff trả lời hội thoại -> gửi thông báo CHAT_MESSAGE cho khách hàng")
    void sendMessage_staffTraLoi_guiThongBaoChoKhachHang() {
        ChatConversation conv = buildConversation(24L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(200L)).thenReturn(Optional.of(staffA));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(24L)).thenReturn(Optional.of(conv));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(104L);
            return m;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.sendMessage(
                200L,
                true,
                new SendChatMessageRequest(24L, ChatMessageType.TEXT, "Chào bạn, tôi đang kiểm tra vé", null, null, null));

        verify(notificationService).notify(
                eq(100L),
                eq(NotificationType.CHAT_MESSAGE),
                eq("Nhân viên hỗ trợ Lê Nhân Viên A đã trả lời tin nhắn"),
                eq("Chào bạn, tôi đang kiểm tra vé"),
                eq("/?openChat=1&conversationId=24"),
                eq("chat:msg:104"));
        verify(notificationService, never()).notify(eq(200L), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Chống IDOR: khách hàng khác không được xem hội thoại không phải của mình")
    void getConversationDetail_khachHangKhac_nemAccessDeniedChongIdor() {
        ChatConversation conv = buildConversation(15L, customer, staffA, ChatConversationStatus.OPEN);
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(15L)).thenReturn(Optional.of(conv));

        assertThatThrownBy(() -> chatService.getConversationDetail(15L, otherCustomer.getId(), false))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    @DisplayName("Chống XSS: lọc toàn bộ thẻ HTML/script trong tin nhắn bằng jsoup trước khi lưu")
    void sendMessage_chuaTheHtmlScript_loaiBoXssTruocKhiLuu() {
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
    @DisplayName("Trả lời tin nhắn: lưu liên kết và trả preview của tin gốc")
    void sendMessage_traLoiTinCungHoiThoai_dinhKemReplyPreview() {
        ChatConversation conv = buildConversation(19L, customer, staffA, ChatConversationStatus.OPEN);
        ChatMessage original = new ChatMessage();
        original.setId(90L);
        original.setConversation(conv);
        original.setSender(customer);
        original.setSenderRole(ChatSenderRole.CUSTOMER);
        original.setMessageType(ChatMessageType.TEXT);
        original.setContent("Tôi muốn đổi vé");
        original.setIsDeleted(false);

        when(userRepository.findWithRoleById(200L)).thenReturn(Optional.of(staffA));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(19L)).thenReturn(Optional.of(conv));
        when(messageRepository.findByIdAndConversationIdAndIsDeletedFalse(90L, 19L))
                .thenReturn(Optional.of(original));
        when(messageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage message = inv.getArgument(0);
            message.setId(91L);
            return message;
        });
        when(conversationRepository.save(any(ChatConversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatMessageResponse response = chatService.sendMessage(
                200L,
                true,
                new SendChatMessageRequest(19L, ChatMessageType.TEXT, "Được, tôi hỗ trợ bạn", null, null, null, 90L));

        assertThat(response.replyTo()).isNotNull();
        assertThat(response.replyTo().id()).isEqualTo(90L);
        assertThat(response.replyTo().content()).isEqualTo("Tôi muốn đổi vé");

        ArgumentCaptor<ChatMessage> messageCaptor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messageRepository).save(messageCaptor.capture());
        assertThat(messageCaptor.getValue().getReplyToMessage()).isSameAs(original);
    }

    @Test
    @DisplayName("Trả lời tin nhắn: từ chối tin gốc không thuộc cùng hội thoại")
    void sendMessage_traLoiTinHoiThoaiKhac_nemNotFound() {
        ChatConversation conv = buildConversation(20L, customer, staffA, ChatConversationStatus.OPEN);
        when(userRepository.findWithRoleById(200L)).thenReturn(Optional.of(staffA));
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(20L)).thenReturn(Optional.of(conv));
        when(messageRepository.findByIdAndConversationIdAndIsDeletedFalse(90L, 20L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> chatService.sendMessage(
                200L,
                true,
                new SendChatMessageRequest(20L, ChatMessageType.TEXT, "Trả lời", null, null, null, 90L)))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode().getHttpStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Chặn gửi tin chéo: nhân viên B không được trả lời hội thoại do nhân viên A phụ trách")
    void sendMessage_nhanVienKhacTraLoiHo_nemAccessDenied() {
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
    void markAsRead_danhDauDaXem_resetSoChuaDocVaBroadcastReadReceipt() {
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
        user.getRoles().add(role);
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
