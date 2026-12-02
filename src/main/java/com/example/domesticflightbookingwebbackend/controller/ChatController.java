package com.example.domesticflightbookingwebbackend.controller;

import com.example.domesticflightbookingwebbackend.common.ApiResponse;
import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.dto.request.chat.CreateConversationRequest;
import com.example.domesticflightbookingwebbackend.dto.request.chat.SendChatMessageRequest;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatConversationResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatMessageResponse;
import com.example.domesticflightbookingwebbackend.security.SecurityUtils;
import com.example.domesticflightbookingwebbackend.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
                request.clientTempId());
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
}
