package com.example.domesticflightbookingwebbackend.controller;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.dto.request.chat.CreateConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.ReassignConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.SendChatMessageRequest;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatAgentResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatAttachmentResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatConversationResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatMessageResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatPresenceResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatUnreadCountResponse;
import com.example.domesticflightbookingwebbackend.dto.response.common.ImageUploadResponse;
import com.example.domesticflightbookingwebbackend.security.SecurityUtils;
import com.example.domesticflightbookingwebbackend.service.ChatPresenceService;
import com.example.domesticflightbookingwebbackend.service.ChatService;
import com.example.domesticflightbookingwebbackend.service.ImageUploadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST API cho hệ thống Chat Realtime hỗ trợ khách hàng (Phase 1 Core).
 *
 * <p>Kết hợp cùng WebSocket STOMP (/ws): REST lo tải lịch sử phân trang, tạo hội thoại,
 * tiếp nhận chống tranh chấp, trả về hàng chờ và đóng hội thoại.
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final ChatPresenceService chatPresenceService;
    private final ImageUploadService imageUploadService;

    @PostMapping("/conversations")
    @PreAuthorize("hasAuthority('CHAT_SELF')")
    public ApiResponse<ChatConversationResponse> createOrGetActive(
            @Valid @RequestBody(required = false) CreateConversationRequest request) {
        Long customerId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success(chatService.createOrGetActiveConversation(customerId, request));
    }

    @GetMapping("/conversations/me")
    @PreAuthorize("hasAuthority('CHAT_SELF')")
    public ApiResponse<PageData<ChatConversationResponse>> listMine(ListQuery query) {
        Long customerId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success(chatService.listMyConversations(customerId, query));
    }

    @GetMapping("/conversations")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_READ')")
    public ApiResponse<PageData<ChatConversationResponse>> listForSupport(
            @RequestParam(name = "tab", defaultValue = "WAITING") String tab,
            @RequestParam(name = "keyword", required = false) String keyword,
            ListQuery query) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success(chatService.listSupportConversations(currentUserId, tab, keyword, query));
    }

    @GetMapping("/conversations/{id}")
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_READ')")
    public ApiResponse<ChatConversationResponse> getDetail(@PathVariable Long id) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isSupport = SecurityUtils.hasAuthority("CHAT_SUPPORT_READ");
        return ApiResponse.success(chatService.getConversationDetail(id, currentUserId, isSupport));
    }

    @GetMapping("/conversations/{id}/messages")
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_READ')")
    public ApiResponse<PageData<ChatMessageResponse>> listMessages(
            @PathVariable Long id,
            @RequestParam(name = "after_id", required = false) Long afterId,
            ListQuery query) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isSupport = SecurityUtils.hasAuthority("CHAT_SUPPORT_READ");
        return ApiResponse.success(chatService.listMessages(id, currentUserId, isSupport, afterId, query));
    }

    @PostMapping("/conversations/{id}/messages")
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_REPLY')")
    public ApiResponse<ChatMessageResponse> sendMessageRest(
            @PathVariable Long id,
            @Valid @RequestBody SendChatMessageRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isSupport = SecurityUtils.hasAuthority("CHAT_SUPPORT_REPLY");
        SendChatMessageRequest normalized = new SendChatMessageRequest(
                id,
                request.messageType(),
                request.content(),
                request.attachmentUrl(),
                request.bookingId(),
                request.clientTempId(),
                request.replyToMessageId());
        return ApiResponse.success(chatService.sendMessage(currentUserId, isSupport, normalized));
    }

    @PostMapping("/conversations/{id}/assign")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_REPLY')")
    public ApiResponse<ChatConversationResponse> assign(@PathVariable Long id) {
        Long staffId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success("Đã tiếp nhận hội thoại", chatService.assignConversation(id, staffId));
    }

    @PostMapping("/conversations/{id}/release")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_REPLY')")
    public ApiResponse<ChatConversationResponse> release(@PathVariable Long id) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.hasAuthority("CHAT_SUPPORT_REASSIGN");
        return ApiResponse.success("Đã trả hội thoại về hàng chờ", chatService.releaseConversation(id, currentUserId, isAdmin));
    }

    @PostMapping("/conversations/{id}/close")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_REPLY')")
    public ApiResponse<ChatConversationResponse> close(@PathVariable Long id) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.hasAuthority("CHAT_SUPPORT_REASSIGN");
        return ApiResponse.success("Đã đóng hội thoại", chatService.closeConversation(id, currentUserId, isAdmin));
    }

    @PostMapping("/conversations/{id}/reassign")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_REASSIGN')")
    public ApiResponse<ChatConversationResponse> reassign(
            @PathVariable Long id,
            @Valid @RequestBody ReassignConversationRequest request) {
        Long adminId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success("Đã chuyển giao hội thoại", chatService.reassignConversation(id, adminId, request));
    }

    @PostMapping("/conversations/{id}/read")
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_READ')")
    public ApiResponse<Void> markAsRead(@PathVariable Long id) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isSupport = SecurityUtils.hasAuthority("CHAT_SUPPORT_READ");
        chatService.markAsRead(id, currentUserId, isSupport);
        return ApiResponse.success("Đã đánh dấu đã đọc", null);
    }

    @GetMapping("/unread-count")
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_READ')")
    public ApiResponse<ChatUnreadCountResponse> getUnreadCount() {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isSupport = SecurityUtils.hasAuthority("CHAT_SUPPORT_READ");
        return ApiResponse.success(chatService.getUnreadCount(currentUserId, isSupport));
    }

    @PostMapping(value = "/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('CHAT_SELF', 'CHAT_SUPPORT_REPLY')")
    public ApiResponse<ChatAttachmentResponse> uploadAttachment(@RequestParam("file") MultipartFile file) {
        ImageUploadResponse uploaded = imageUploadService.uploadAdminImage(file);
        return ApiResponse.success(
                "Tải ảnh đính kèm thành công",
                new ChatAttachmentResponse(
                        uploaded.url(),
                        uploaded.fileName(),
                        uploaded.contentType(),
                        uploaded.size()));
    }

    @GetMapping("/agents")
    @PreAuthorize("hasAuthority('CHAT_SUPPORT_REASSIGN')")
    public ApiResponse<List<ChatAgentResponse>> listSupportAgents() {
        return ApiResponse.success(chatService.listSupportAgents());
    }

    @GetMapping("/presence")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<ChatPresenceResponse> getPresence() {
        return ApiResponse.success(chatPresenceService.getPresenceSnapshot());
    }
}
