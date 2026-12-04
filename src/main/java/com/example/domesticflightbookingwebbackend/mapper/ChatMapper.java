package com.example.domesticflightbookingwebbackend.mapper;

import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatBookingSummaryResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatConversationResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatMessageResponse;
import com.example.domesticflightbookingwebbackend.dto.response.chat.ChatReplyPreviewResponse;
import com.example.domesticflightbookingwebbackend.entity.Booking;
import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.entity.ChatMessage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMapper {

    @Mapping(target = "status", expression = "java(booking.getStatus() != null ? booking.getStatus().name() : null)")
    @Mapping(target = "tripType", expression = "java(booking.getTripType() != null ? booking.getTripType().name() : null)")
    ChatBookingSummaryResponse toBookingSummary(Booking booking);

    @Mapping(target = "customerId", source = "customer.id")
    @Mapping(target = "customerName", source = "customer.fullName")
    @Mapping(target = "customerEmail", source = "customer.email")
    @Mapping(target = "customerPhone", source = "customer.phone")
    @Mapping(target = "customerAvatarUrl", source = "customer.avatarUrl")
    @Mapping(target = "assignedStaffId", source = "assignedStaff.id")
    @Mapping(target = "assignedStaffName", source = "assignedStaff.fullName")
    @Mapping(target = "status", expression = "java(conversation.getStatus() != null ? conversation.getStatus().name() : null)")
    @Mapping(target = "booking", source = "booking")
    ChatConversationResponse toConversationResponse(ChatConversation conversation);

    @Mapping(target = "conversationId", source = "message.conversation.id")
    @Mapping(target = "senderId", source = "message.sender.id")
    @Mapping(target = "senderName", expression = "java(message.getSender() != null ? message.getSender().getFullName() : \"Hệ thống\")")
    @Mapping(target = "senderRole", expression = "java(message.getSenderRole() != null ? message.getSenderRole().name() : null)")
    @Mapping(target = "messageType", expression = "java(message.getMessageType() != null ? message.getMessageType().name() : null)")
    @Mapping(target = "booking", source = "message.booking")
    @Mapping(target = "replyTo", source = "message.replyToMessage")
    @Mapping(target = "clientTempId", source = "clientTempId")
    ChatMessageResponse toMessageResponse(ChatMessage message, String clientTempId);

    @Mapping(target = "id", source = "message.id")
    @Mapping(target = "senderName", expression = "java(message.getSender() != null ? message.getSender().getFullName() : \"Hệ thống\")")
    @Mapping(target = "senderRole", expression = "java(message.getSenderRole() != null ? message.getSenderRole().name() : null)")
    @Mapping(target = "messageType", expression = "java(message.getMessageType() != null ? message.getMessageType().name() : null)")
    ChatReplyPreviewResponse toReplyPreview(ChatMessage message);
}
