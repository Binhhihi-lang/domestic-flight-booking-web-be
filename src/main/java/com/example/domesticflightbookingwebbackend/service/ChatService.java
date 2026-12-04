package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.common.PageMapper;
import com.example.domesticflightbookingwebbackend.dto.request.chat.ChatTypingRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.CreateConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.ReassignConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.SendChatMessageRequest;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatAgentResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatConversationResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatEventMessage;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatMessageResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatUnreadCountResponse;
import com.example.domesticflightbookingwebbackend.entity.Booking;
import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.entity.ChatConversationStatus;
import com.example.domesticflightbookingwebbackend.entity.ChatMessage;
import com.example.domesticflightbookingwebbackend.entity.ChatMessageType;
import com.example.domesticflightbookingwebbackend.entity.ChatSenderRole;
import com.example.domesticflightbookingwebbackend.entity.NotificationType;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.mapper.ChatMapper;
import com.example.domesticflightbookingwebbackend.repository.BookingRepository;
import com.example.domesticflightbookingwebbackend.repository.ChatConversationRepository;
import com.example.domesticflightbookingwebbackend.repository.ChatMessageRepository;
import com.example.domesticflightbookingwebbackend.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Nghiệp vụ cốt lõi của hệ thống Chat Realtime hỗ trợ khách hàng.
 *
 * <ul>
 *   <li>Hybrid Auto-Routing: tự động phân bổ hội thoại mới cho STAFF/ADMIN đang online có ít
 *       hội thoại OPEN nhất (hòa thì chọn ngẫu nhiên); nếu không có ai online thì đưa vào hàng chờ WAITING.</li>
 *   <li>Chống tranh chấp tiếp nhận: sử dụng Atomic Conditional SQL Update tại PostgreSQL.</li>
 *   <li>Chống IDOR & XSS: kiểm tra chủ sở hữu hội thoại, lọc HTML bằng jsoup.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    public static final String QUEUE_TOPIC = "/topic/chat/queue";
    private static final String CONVERSATION_TOPIC_PREFIX = "/topic/chat/conversations/";
    private static final List<ChatConversationStatus> ACTIVE_STATUSES =
            List.of(ChatConversationStatus.WAITING, ChatConversationStatus.OPEN);

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final ChatMapper chatMapper;
    private final ChatPresenceService chatPresenceService;
    private final SimpMessagingTemplate messagingTemplate;
    private final NotificationService notificationService;

    /**
     * Khách hàng lấy hội thoại đang mở (WAITING/OPEN) hoặc tạo mới với Hybrid Auto-Routing.
     */
    @Transactional
    public ChatConversationResponse createOrGetActiveConversation(Long customerId, CreateConversationRequest request) {
        User customer = loadActiveUser(customerId);

        Optional<ChatConversation> existingOpt = conversationRepository
                .findFirstByCustomerIdAndStatusInAndIsDeletedFalseOrderByIdDesc(customerId, ACTIVE_STATUSES);

        ChatConversation conversation;
        boolean newlyCreated = false;

        if (existingOpt.isPresent()) {
            conversation = existingOpt.get();
            if (request != null && request.bookingId() != null && conversation.getBooking() == null) {
                Booking booking = loadOwnedBooking(customerId, request.bookingId());
                conversation.setBooking(booking);
                conversation.setUpdatedAt(LocalDateTime.now());
                conversation = conversationRepository.save(conversation);
            }
        } else {
            conversation = new ChatConversation();
            conversation.setCustomer(customer);
            if (request != null && request.bookingId() != null) {
                conversation.setBooking(loadOwnedBooking(customerId, request.bookingId()));
            }

            // Hybrid Auto-Routing: chọn nhân viên đang online có ít hội thoại OPEN nhất
            Optional<User> autoAssignedStaff = selectLeastBusyOnlineStaff();
            LocalDateTime now = LocalDateTime.now();
            if (autoAssignedStaff.isPresent()) {
                conversation.setAssignedStaff(autoAssignedStaff.get());
                conversation.setStatus(ChatConversationStatus.OPEN);
                conversation.setAssignedAt(now);
            } else {
                conversation.setStatus(ChatConversationStatus.WAITING);
            }
            conversation.setCreatedAt(now);
            conversation.setUpdatedAt(now);
            conversation.setLastMessageAt(now);
            conversation = conversationRepository.save(conversation);
            newlyCreated = true;

            if (autoAssignedStaff.isPresent()) {
                createSystemNotice(conversation,
                        "Hệ thống đã tự động kết nối bạn với nhân viên hỗ trợ " + autoAssignedStaff.get().getFullName() + ".");
            } else {
                createSystemNotice(conversation,
                        "Yêu cầu hỗ trợ của bạn đã vào hàng chờ. Nhân viên sẽ tiếp nhận trong giây lát.");
            }
        }

        if (request != null && request.initialMessage() != null && !request.initialMessage().isBlank()) {
            SendChatMessageRequest msgReq = new SendChatMessageRequest(
                    conversation.getId(),
                    ChatMessageType.TEXT,
                    request.initialMessage(),
                    null,
                    null,
                    null);
            sendMessageInternal(customer, conversation, msgReq, true);
            conversation = loadConversationOrThrow(conversation.getId());
        } else if (newlyCreated) {
            ChatConversationResponse resp = chatMapper.toConversationResponse(conversation);
            broadcastQueueEvent(ChatEventMessage.conversationEvent(
                    "CONVERSATION_CREATED", resp, customer.getId(), customer.getFullName(), ChatSenderRole.CUSTOMER.name()));
            return resp;
        }

        return chatMapper.toConversationResponse(conversation);
    }

    @Transactional(readOnly = true)
    public PageData<ChatConversationResponse> listMyConversations(Long customerId, ListQuery query) {
        Pageable pageable = PageRequest.of(
                Math.max(0, query.getPage() - 1),
                Math.min(Math.max(1, query.getSize()), 50));
        Page<ChatConversation> page = conversationRepository
                .findByCustomerIdAndIsDeletedFalseOrderByLastMessageAtDescIdDesc(customerId, pageable);
        return PageMapper.toPageData(page.map(chatMapper::toConversationResponse));
    }

    @Transactional(readOnly = true)
    public PageData<ChatConversationResponse> listSupportConversations(
            Long currentUserId, String tab, String keyword, ListQuery query) {
        String normalizedTab = tab == null ? "WAITING" : tab.trim().toUpperCase(Locale.ROOT);
        String trimmedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        Specification<ChatConversation> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("isDeleted")));

            switch (normalizedTab) {
                case "WAITING" -> predicates.add(cb.equal(root.get("status"), ChatConversationStatus.WAITING));
                case "MINE" -> {
                    predicates.add(cb.equal(root.get("status"), ChatConversationStatus.OPEN));
                    predicates.add(cb.equal(root.get("assignedStaff").get("id"), currentUserId));
                }
                case "CLOSED" -> predicates.add(cb.equal(root.get("status"), ChatConversationStatus.CLOSED));
                case "ALL" -> {
                    // Không lọc status
                }
                default -> predicates.add(cb.equal(root.get("status"), ChatConversationStatus.WAITING));
            }

            if (!trimmedKeyword.isEmpty()) {
                String pattern = "%" + trimmedKeyword + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("customer").get("fullName")), pattern),
                        cb.like(cb.lower(root.get("customer").get("email")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("lastMessagePreview"), "")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(
                Math.max(0, query.getPage() - 1),
                Math.min(Math.max(1, query.getSize()), 50),
                Sort.by(Sort.Order.desc("lastMessageAt"), Sort.Order.desc("id")));

        Page<ChatConversation> page = conversationRepository.findAll(spec, pageable);
        return PageMapper.toPageData(page.map(chatMapper::toConversationResponse));
    }

    @Transactional(readOnly = true)
    public ChatConversationResponse getConversationDetail(Long conversationId, Long currentUserId, boolean isSupport) {
        ChatConversation conversation = loadConversationOrThrow(conversationId);
        ensureCanViewConversation(conversation, currentUserId, isSupport);
        return chatMapper.toConversationResponse(conversation);
    }

    @Transactional(readOnly = true)
    public PageData<ChatMessageResponse> listMessages(
            Long conversationId, Long currentUserId, boolean isSupport, Long afterId, ListQuery query) {
        ChatConversation conversation = loadConversationOrThrow(conversationId);
        ensureCanViewConversation(conversation, currentUserId, isSupport);

        if (afterId != null && afterId > 0) {
            List<ChatMessageResponse> missed = messageRepository
                    .findByConversationIdAndIdGreaterThanAndIsDeletedFalseOrderByIdAsc(conversationId, afterId)
                    .stream()
                    .map(m -> chatMapper.toMessageResponse(m, null))
                    .toList();
            return new PageData<>(missed, new PageData.Pagination(1, Math.max(missed.size(), 1), missed.size(), 1));
        }

        Pageable pageable = PageRequest.of(
                Math.max(0, query.getPage() - 1),
                Math.min(Math.max(1, query.getSize()), 100));
        Page<ChatMessage> page = messageRepository
                .findByConversationIdAndIsDeletedFalseOrderByIdDesc(conversationId, pageable);

        List<ChatMessageResponse> chronological = new ArrayList<>(
                page.getContent().stream().map(m -> chatMapper.toMessageResponse(m, null)).toList());
        Collections.reverse(chronological);

        return new PageData<>(
                chronological,
                new PageData.Pagination(
                        page.getNumber() + 1,
                        page.getSize(),
                        page.getTotalElements(),
                        page.getTotalPages()));
    }

    /**
     * Nhân viên / Admin bấm Tiếp nhận hội thoại đang WAITING.
     * Dùng Atomic Conditional SQL Update để chống tranh chấp tuyệt đối.
     */
    @Transactional
    public ChatConversationResponse assignConversation(Long conversationId, Long staffId) {
        User staff = loadActiveSupportUser(staffId);
        ChatConversation existing = loadConversationOrThrow(conversationId);

        if (existing.getStatus() == ChatConversationStatus.CLOSED) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Hội thoại đã đóng, không thể tiếp nhận");
        }

        int updated = conversationRepository.assignAtomically(conversationId, staffId, LocalDateTime.now());
        if (updated == 0) {
            ChatConversation latest = loadConversationOrThrow(conversationId);
            String ownerName = latest.getAssignedStaff() != null
                    ? latest.getAssignedStaff().getFullName()
                    : "nhân viên khác";
            throw new AppException(
                    ErrorCode.BUSINESS_RULE_VIOLATION,
                    "Hội thoại này vừa được " + ownerName + " tiếp nhận");
        }

        ChatConversation assigned = loadConversationOrThrow(conversationId);
        ChatMessage notice = createSystemNotice(
                assigned, "Nhân viên " + staff.getFullName() + " đã tiếp nhận hỗ trợ hội thoại.");

        ChatConversationResponse convResp = chatMapper.toConversationResponse(assigned);
        ChatMessageResponse msgResp = chatMapper.toMessageResponse(notice, null);

        broadcastConversationEvent(conversationId, ChatEventMessage.messageNew(convResp, msgResp));
        broadcastQueueEvent(ChatEventMessage.conversationEvent(
                "CONVERSATION_ASSIGNED", convResp, staff.getId(), staff.getFullName(), staff.getRole().getName()));

        return convResp;
    }

    /**
     * Nhân viên đang phụ trách (hoặc Admin) trả hội thoại về hàng chờ WAITING.
     */
    @Transactional
    public ChatConversationResponse releaseConversation(Long conversationId, Long currentUserId, boolean isAdmin) {
        User actor = loadActiveSupportUser(currentUserId);
        ChatConversation conversation = loadConversationOrThrow(conversationId);

        if (conversation.getStatus() != ChatConversationStatus.OPEN) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Chỉ có thể trả về hàng chờ khi hội thoại đang mở");
        }
        if (!isAdmin && (conversation.getAssignedStaff() == null
                || !conversation.getAssignedStaff().getId().equals(currentUserId))) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Bạn không phải nhân viên đang phụ trách hội thoại này");
        }

        conversation.setAssignedStaff(null);
        conversation.setAssignedAt(null);
        conversation.setStatus(ChatConversationStatus.WAITING);
        conversation.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conversation);

        ChatMessage notice = createSystemNotice(
                conversation, actor.getFullName() + " đã chuyển hội thoại về hàng chờ để nhân viên khác hỗ trợ.");

        ChatConversationResponse convResp = chatMapper.toConversationResponse(conversation);
        ChatMessageResponse msgResp = chatMapper.toMessageResponse(notice, null);

        broadcastConversationEvent(conversationId, ChatEventMessage.messageNew(convResp, msgResp));
        broadcastQueueEvent(ChatEventMessage.conversationEvent(
                "CONVERSATION_RELEASED", convResp, actor.getId(), actor.getFullName(), actor.getRole().getName()));

        return convResp;
    }

    /**
     * Đóng hội thoại hỗ trợ.
     */
    @Transactional
    public ChatConversationResponse closeConversation(Long conversationId, Long currentUserId, boolean isAdmin) {
        User actor = loadActiveSupportUser(currentUserId);
        ChatConversation conversation = loadConversationOrThrow(conversationId);

        if (conversation.getStatus() == ChatConversationStatus.CLOSED) {
            return chatMapper.toConversationResponse(conversation);
        }
        if (!isAdmin && conversation.getAssignedStaff() != null
                && !conversation.getAssignedStaff().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Chỉ nhân viên đang phụ trách hoặc quản trị viên mới được đóng hội thoại này");
        }

        LocalDateTime now = LocalDateTime.now();
        conversation.setStatus(ChatConversationStatus.CLOSED);
        conversation.setClosedAt(now);
        conversation.setClosedBy(actor);
        conversation.setUpdatedAt(now);
        conversationRepository.save(conversation);

        ChatMessage notice = createSystemNotice(
                conversation, "Phiên hỗ trợ đã kết thúc bởi " + actor.getFullName() + ". Cảm ơn bạn đã liên hệ!");

        ChatConversationResponse convResp = chatMapper.toConversationResponse(conversation);
        ChatMessageResponse msgResp = chatMapper.toMessageResponse(notice, null);

        broadcastConversationEvent(conversationId, ChatEventMessage.messageNew(convResp, msgResp));
        broadcastQueueEvent(ChatEventMessage.conversationEvent(
                "CONVERSATION_CLOSED", convResp, actor.getId(), actor.getFullName(), actor.getRole().getName()));

        return convResp;
    }

    /**
     * Gửi tin nhắn (được gọi từ STOMP {@code /app/chat.send} hoặc REST).
     */
    @Transactional
    public ChatMessageResponse sendMessage(Long senderId, boolean isSupport, SendChatMessageRequest request) {
        User sender = loadActiveUser(senderId);
        ChatConversation conversation = loadConversationOrThrow(request.conversationId());
        if (isSupport) {
            chatPresenceService.refreshStaffPresence(senderId);
        }
        return sendMessageInternal(sender, conversation, request, !isSupport);
    }

    private ChatMessageResponse sendMessageInternal(
            User sender, ChatConversation conversation, SendChatMessageRequest request, boolean asCustomer) {
        if (conversation.getStatus() == ChatConversationStatus.CLOSED) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Hội thoại đã đóng, vui lòng tạo phiên hỗ trợ mới");
        }

        String roleName = sender.getRole() != null ? sender.getRole().getName() : "CUSTOMER";
        boolean isAdmin = "ADMIN".equals(roleName);

        if (asCustomer) {
            if (!conversation.getCustomer().getId().equals(sender.getId())) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền gửi tin vào hội thoại này");
            }
        } else {
            // Chặn nhân viên khác nhắn đè vào hội thoại đang do người khác xử lý
            if (conversation.getStatus() == ChatConversationStatus.WAITING) {
                throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Vui lòng bấm Tiếp nhận hội thoại trước khi trả lời");
            }
            if (!isAdmin && (conversation.getAssignedStaff() == null
                    || !conversation.getAssignedStaff().getId().equals(sender.getId()))) {
                throw new AppException(ErrorCode.ACCESS_DENIED, "Hội thoại này đang được nhân viên khác phụ trách");
            }
        }

        ChatMessageType type = request.messageType() != null ? request.messageType() : ChatMessageType.TEXT;
        if (type == ChatMessageType.SYSTEM_NOTICE) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Không thể gửi loại tin nhắn hệ thống");
        }

        ChatMessage replyToMessage = null;
        if (request.replyToMessageId() != null) {
            replyToMessage = messageRepository
                    .findByIdAndConversationIdAndIsDeletedFalse(request.replyToMessageId(), conversation.getId())
                    .orElseThrow(() -> new AppException(
                            ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tin nhắn cần trả lời trong hội thoại này"));
            if (replyToMessage.getMessageType() == ChatMessageType.SYSTEM_NOTICE) {
                throw new AppException(ErrorCode.VALIDATION_ERROR, "Không thể trả lời thông báo hệ thống");
            }
        }

        String cleanContent = sanitizePlainText(request.content());
        String attachmentUrl = request.attachmentUrl() != null ? request.attachmentUrl().trim() : null;
        Booking attachedBooking = null;

        if (type == ChatMessageType.TEXT && cleanContent.isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Nội dung tin nhắn không được để trống");
        }
        if (type == ChatMessageType.IMAGE && (attachmentUrl == null || attachmentUrl.isBlank())) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Thiếu đường dẫn ảnh đính kèm");
        }
        if (type == ChatMessageType.BOOKING_CARD) {
            if (request.bookingId() == null) {
                throw new AppException(ErrorCode.VALIDATION_ERROR, "Thiếu mã đơn đặt vé để gửi thẻ thông tin");
            }
            attachedBooking = asCustomer
                    ? loadOwnedBooking(sender.getId(), request.bookingId())
                    : bookingRepository.findWithUserById(request.bookingId())
                            .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn đặt vé"));
            if (conversation.getBooking() == null) {
                conversation.setBooking(attachedBooking);
            }
            if (cleanContent.isEmpty()) {
                cleanContent = "Đính kèm đơn đặt vé " + attachedBooking.getBookingCode();
            }
        }

        ChatSenderRole senderRole = asCustomer
                ? ChatSenderRole.CUSTOMER
                : (isAdmin ? ChatSenderRole.ADMIN : ChatSenderRole.STAFF);

        LocalDateTime now = LocalDateTime.now();
        ChatMessage message = new ChatMessage();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setSenderRole(senderRole);
        message.setMessageType(type);
        message.setContent(cleanContent);
        message.setAttachmentUrl(attachmentUrl);
        message.setReplyToMessage(replyToMessage);
        message.setBooking(attachedBooking);
        message.setCreatedAt(now);
        message = messageRepository.save(message);

        String preview = buildPreview(type, cleanContent);
        conversation.setLastMessagePreview(preview);
        conversation.setLastMessageAt(now);
        conversation.setUpdatedAt(now);
        if (asCustomer) {
            conversation.setUnreadStaffCount(conversation.getUnreadStaffCount() + 1);
        } else {
            conversation.setUnreadCustomerCount(conversation.getUnreadCustomerCount() + 1);
        }
        conversation = conversationRepository.save(conversation);

        if (asCustomer) {
            notifyOnCustomerMessage(conversation, sender, message, preview);
        } else {
            notifyOnSupportReply(conversation, sender, senderRole, message, preview);
        }

        ChatConversationResponse convResp = chatMapper.toConversationResponse(conversation);
        ChatMessageResponse msgResp = chatMapper.toMessageResponse(message, request.clientTempId());

        ChatEventMessage event = ChatEventMessage.messageNew(convResp, msgResp);
        broadcastConversationEvent(conversation.getId(), event);
        broadcastQueueEvent(event);

        return msgResp;
    }

    /**
     * Phát trạng thái đang nhập (typing) tới kênh hội thoại — không lưu xuống database.
     */
    @Transactional(readOnly = true)
    public void sendTyping(Long senderId, boolean isSupport, ChatTypingRequest request) {
        if (request == null || request.conversationId() == null) {
            return;
        }
        User sender = loadActiveUser(senderId);
        ChatConversation conversation = loadConversationOrThrow(request.conversationId());
        ensureCanViewConversation(conversation, senderId, isSupport);

        String roleName = isSupport
                ? (sender.getRole() != null ? sender.getRole().getName() : ChatSenderRole.STAFF.name())
                : ChatSenderRole.CUSTOMER.name();
        boolean typing = Boolean.TRUE.equals(request.isTyping());
        broadcastConversationEvent(
                conversation.getId(),
                ChatEventMessage.typing(conversation.getId(), sender.getId(), sender.getFullName(), roleName, typing));
    }

    /**
     * Đánh dấu đã đọc các tin nhắn từ phía đối diện, đặt lại bộ đếm chưa đọc về 0,
     * đồng thời phát {@code READ_RECEIPT} vào hội thoại và {@code CONVERSATION_UPDATED} tới hàng chờ.
     */
    @Transactional
    public void markAsRead(Long conversationId, Long readerId, boolean isSupport) {
        User reader = loadActiveUser(readerId);
        ChatConversation conversation = loadConversationOrThrow(conversationId);
        ensureCanViewConversation(conversation, readerId, isSupport);

        LocalDateTime now = LocalDateTime.now();
        if (isSupport) {
            messageRepository.markMessagesRead(conversationId, List.of(ChatSenderRole.CUSTOMER), now);
            conversation.setUnreadStaffCount(0);
        } else {
            messageRepository.markMessagesRead(
                    conversationId, List.of(ChatSenderRole.STAFF, ChatSenderRole.ADMIN), now);
            conversation.setUnreadCustomerCount(0);
        }
        conversation.setUpdatedAt(now);
        conversation = conversationRepository.save(conversation);

        String roleName = isSupport
                ? (reader.getRole() != null ? reader.getRole().getName() : ChatSenderRole.STAFF.name())
                : ChatSenderRole.CUSTOMER.name();
        ChatConversationResponse convResp = chatMapper.toConversationResponse(conversation);

        broadcastConversationEvent(
                conversationId,
                ChatEventMessage.readReceipt(conversationId, reader.getId(), reader.getFullName(), roleName));
        broadcastQueueEvent(ChatEventMessage.conversationEvent(
                "CONVERSATION_UPDATED", convResp, reader.getId(), reader.getFullName(), roleName));
    }

    /**
     * Trả về số tin nhắn chưa đọc cho khách hàng hoặc số hội thoại đang chờ / chưa đọc cho nhân viên.
     */
    @Transactional(readOnly = true)
    public ChatUnreadCountResponse getUnreadCount(Long currentUserId, boolean isSupport) {
        if (isSupport) {
            long waitingCount = conversationRepository.countByStatusAndIsDeletedFalse(ChatConversationStatus.WAITING);
            long unreadCount = conversationRepository.sumUnreadForStaff(currentUserId);
            return new ChatUnreadCountResponse(unreadCount, waitingCount);
        }
        long unreadCount = conversationRepository.sumUnreadForCustomer(currentUserId);
        return new ChatUnreadCountResponse(unreadCount, 0L);
    }

    /**
     * Quản trị viên chuyển giao hội thoại (từ {@code WAITING} hoặc {@code OPEN}) sang nhân viên khác.
     */
    @Transactional
    public ChatConversationResponse reassignConversation(
            Long conversationId, Long adminId, ReassignConversationRequest request) {
        User admin = loadActiveSupportUser(adminId);
        User targetStaff = loadActiveSupportUser(request.targetStaffId());
        ChatConversation conversation = loadConversationOrThrow(conversationId);

        if (conversation.getStatus() == ChatConversationStatus.CLOSED) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Hội thoại đã đóng, không thể chuyển giao");
        }
        if (conversation.getStatus() == ChatConversationStatus.OPEN
                && conversation.getAssignedStaff() != null
                && conversation.getAssignedStaff().getId().equals(targetStaff.getId())) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "Hội thoại đang do nhân viên này phụ trách");
        }

        LocalDateTime now = LocalDateTime.now();
        conversation.setAssignedStaff(targetStaff);
        conversation.setStatus(ChatConversationStatus.OPEN);
        conversation.setAssignedAt(now);
        conversation.setUpdatedAt(now);
        conversation = conversationRepository.save(conversation);

        ChatMessage notice = createSystemNotice(
                conversation,
                "Quản trị viên " + admin.getFullName() + " đã chuyển giao hội thoại cho nhân viên "
                        + targetStaff.getFullName() + ".");

        notifyOnConversationReassigned(conversation, admin, targetStaff, notice);

        ChatConversationResponse convResp = chatMapper.toConversationResponse(conversation);
        ChatMessageResponse msgResp = chatMapper.toMessageResponse(notice, null);

        broadcastConversationEvent(conversationId, ChatEventMessage.messageNew(convResp, msgResp));
        broadcastQueueEvent(ChatEventMessage.conversationEvent(
                "CONVERSATION_ASSIGNED", convResp, admin.getId(), admin.getFullName(), admin.getRole().getName()));

        return convResp;
    }

    /**
     * Danh sách nhân viên {@code STAFF}/{@code ADMIN} đang hoạt động kèm trạng thái trực tuyến
     * và số hội thoại {@code OPEN} hiện tại để Admin chọn chuyển giao.
     */
    @Transactional(readOnly = true)
    public List<ChatAgentResponse> listSupportAgents() {
        List<User> agents = userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("STAFF", "ADMIN"));
        if (agents.isEmpty()) {
            return List.of();
        }

        Set<Long> onlineIds = chatPresenceService.getOnlineStaffIds();
        List<Long> agentIds = agents.stream().map(User::getId).toList();
        Map<Long, Long> openCounts = new HashMap<>();
        for (Object[] row : conversationRepository.countOpenConversationsByStaffIds(agentIds)) {
            openCounts.put((Long) row[0], (Long) row[1]);
        }

        return agents.stream()
                .map(u -> {
                    boolean isOnline = onlineIds.contains(u.getId());
                    long openCount = openCounts.getOrDefault(u.getId(), 0L);
                    String role = u.getRole() != null ? u.getRole().getName() : "STAFF";
                    return new ChatAgentResponse(
                            u.getId(),
                            u.getFullName(),
                            u.getEmail(),
                            u.getAvatarUrl(),
                            role,
                            isOnline,
                            isOnline,
                            openCount,
                            openCount);
                })
                .sorted((a, b) -> {
                    int onlineCmp = Boolean.compare(b.online(), a.online());
                    if (onlineCmp != 0) {
                        return onlineCmp;
                    }
                    return Long.compare(a.openConversationCount(), b.openConversationCount());
                })
                .toList();
    }

    /**
     * Chọn nhân viên STAFF/ADMIN đang online có số hội thoại OPEN ít nhất (hòa thì chọn ngẫu nhiên).
     */
    Optional<User> selectLeastBusyOnlineStaff() {
        Set<Long> onlineIds = chatPresenceService.getOnlineStaffIds();
        if (onlineIds.isEmpty()) {
            return Optional.empty();
        }

        List<User> activeCandidates = userRepository
                .findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("STAFF", "ADMIN"))
                .stream()
                .filter(u -> onlineIds.contains(u.getId()))
                .toList();

        if (activeCandidates.isEmpty()) {
            return Optional.empty();
        }

        List<Long> candidateIds = activeCandidates.stream().map(User::getId).toList();
        Map<Long, Long> loadByStaff = new HashMap<>();
        for (Long id : candidateIds) {
            loadByStaff.put(id, 0L);
        }
        for (Object[] row : conversationRepository.countOpenConversationsByStaffIds(candidateIds)) {
            loadByStaff.put((Long) row[0], (Long) row[1]);
        }

        long minLoad = loadByStaff.values().stream().mapToLong(Long::longValue).min().orElse(0L);
        List<User> leastBusy = activeCandidates.stream()
                .filter(u -> loadByStaff.getOrDefault(u.getId(), 0L) == minLoad)
                .toList();

        int randomIndex = ThreadLocalRandom.current().nextInt(leastBusy.size());
        return Optional.of(leastBusy.get(randomIndex));
    }

    protected ChatMessage createSystemNotice(ChatConversation conversation, String content) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage notice = new ChatMessage();
        notice.setConversation(conversation);
        notice.setSender(null);
        notice.setSenderRole(ChatSenderRole.SYSTEM);
        notice.setMessageType(ChatMessageType.SYSTEM_NOTICE);
        notice.setContent(content);
        notice.setIsRead(true);
        notice.setReadAt(now);
        notice.setCreatedAt(now);
        return messageRepository.save(notice);
    }

    protected void broadcastConversationEvent(Long conversationId, ChatEventMessage event) {
        messagingTemplate.convertAndSend(CONVERSATION_TOPIC_PREFIX + conversationId, event);
    }

    protected void broadcastQueueEvent(ChatEventMessage event) {
        messagingTemplate.convertAndSend(QUEUE_TOPIC, event);
    }

    protected ChatConversation loadConversationOrThrow(Long id) {
        return conversationRepository.findDetailByIdAndIsDeletedFalse(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy cuộc hội thoại"));
    }

    protected User loadActiveUser(Long userId) {
        User user = userRepository.findWithRoleById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng"));
        if (Boolean.TRUE.equals(user.getIsDeleted()) || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new AppException(ErrorCode.ACCOUNT_INACTIVE);
        }
        return user;
    }

    protected User loadActiveSupportUser(Long userId) {
        User user = loadActiveUser(userId);
        String role = user.getRole() != null ? user.getRole().getName() : "";
        if (!"STAFF".equals(role) && !"ADMIN".equals(role)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Tài khoản không thuộc nhóm nhân viên hỗ trợ");
        }
        return user;
    }

    protected Booking loadOwnedBooking(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findWithUserById(bookingId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn đặt vé"));
        if (!booking.getUser().getId().equals(customerId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Bạn không phải chủ sở hữu đơn đặt vé này");
        }
        return booking;
    }

    protected void ensureCanViewConversation(ChatConversation conversation, Long currentUserId, boolean isSupport) {
        if (isSupport) {
            return;
        }
        if (!conversation.getCustomer().getId().equals(currentUserId)) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền xem cuộc hội thoại này");
        }
    }

    protected String sanitizePlainText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return Jsoup.clean(raw, Safelist.none()).trim();
    }

    private void notifyOnCustomerMessage(
            ChatConversation conversation, User customer, ChatMessage message, String preview) {
        Set<Long> recipientIds = new LinkedHashSet<>();
        if (conversation.getAssignedStaff() != null && conversation.getAssignedStaff().getId() != null) {
            recipientIds.add(conversation.getAssignedStaff().getId());
            List<User> admins = userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(List.of("ADMIN"));
            for (User admin : admins) {
                if (admin.getId() != null) {
                    recipientIds.add(admin.getId());
                }
            }
        } else {
            List<User> supportUsers = userRepository.findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(
                    List.of("STAFF", "ADMIN"));
            for (User support : supportUsers) {
                if (support.getId() != null) {
                    recipientIds.add(support.getId());
                }
            }
        }
        recipientIds.remove(customer.getId());

        String title = "Tin nhắn mới từ " + customer.getFullName();
        String linkUrl = "/admin/support-chat?conversationId=" + conversation.getId();
        String dedupeKey = "chat:msg:" + message.getId();

        for (Long recipientId : recipientIds) {
            notificationService.notify(
                    recipientId,
                    NotificationType.CHAT_MESSAGE,
                    title,
                    preview,
                    linkUrl,
                    dedupeKey);
        }
    }

    private void notifyOnSupportReply(
            ChatConversation conversation, User sender, ChatSenderRole senderRole, ChatMessage message, String preview) {
        User customer = conversation.getCustomer();
        if (customer == null || customer.getId() == null || customer.getId().equals(sender.getId())) {
            return;
        }

        String title = senderRole == ChatSenderRole.ADMIN
                ? "Quản trị viên " + sender.getFullName() + " đã trả lời tin nhắn"
                : "Nhân viên hỗ trợ " + sender.getFullName() + " đã trả lời tin nhắn";
        String linkUrl = "/?openChat=1&conversationId=" + conversation.getId();
        String dedupeKey = "chat:msg:" + message.getId();

        notificationService.notify(
                customer.getId(),
                NotificationType.CHAT_MESSAGE,
                title,
                preview,
                linkUrl,
                dedupeKey);
    }

    private void notifyOnConversationReassigned(
            ChatConversation conversation, User admin, User targetStaff, ChatMessage notice) {
        if (targetStaff == null || targetStaff.getId() == null || targetStaff.getId().equals(admin.getId())) {
            return;
        }

        String customerName = conversation.getCustomer() != null
                ? conversation.getCustomer().getFullName()
                : "khách hàng";
        String title = "Bạn được chuyển tiếp cuộc hội thoại hỗ trợ";
        String body = admin.getFullName() + " đã chuyển tiếp hội thoại của khách hàng " + customerName + " cho bạn.";
        String linkUrl = "/admin/support-chat?conversationId=" + conversation.getId();
        String dedupeKey = "chat:reassign:" + conversation.getId() + ":msg:" + notice.getId();

        notificationService.notify(
                targetStaff.getId(),
                NotificationType.CHAT_CONVERSATION_ASSIGNED,
                title,
                body,
                linkUrl,
                dedupeKey);
    }

    private String buildPreview(ChatMessageType type, String cleanContent) {
        String preview = switch (type) {
            case IMAGE -> cleanContent.isEmpty() ? "[Hình ảnh]" : "[Hình ảnh] " + cleanContent;
            case BOOKING_CARD -> cleanContent.isEmpty() ? "[Thông tin đơn đặt vé]" : cleanContent;
            default -> cleanContent;
        };
        return preview.length() > 160 ? preview.substring(0, 157) + "..." : preview;
    }
}
