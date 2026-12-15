package com.example.domesticflightbookingwebbackend.config;

import com.example.domesticflightbookingwebbackend.entity.ChatConversation;
import com.example.domesticflightbookingwebbackend.entity.User;
import com.example.domesticflightbookingwebbackend.repository.ChatConversationRepository;
import com.example.domesticflightbookingwebbackend.service.ChatPresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebSocketAuthChannelInterceptor — Xác thực JWT CONNECT & Chống IDOR SUBSCRIBE")
class WebSocketAuthChannelInterceptorTest {

    @Mock
    private CustomJwtDecoder customJwtDecoder;
    @Mock
    private CustomJwtAuthenticationConverter jwtAuthenticationConverter;
    @Mock
    private ChatConversationRepository conversationRepository;
    @Mock
    private ChatPresenceService chatPresenceService;
    @Mock
    private MessageChannel channel;

    private WebSocketAuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthChannelInterceptor(
                customJwtDecoder,
                jwtAuthenticationConverter,
                conversationRepository,
                chatPresenceService);
    }

    @Test
    @DisplayName("CONNECT hợp lệ: giải mã JWT, gắn Principal và đánh dấu nhân viên online")
    void preSend_connectBearerHopLe_ganPrincipalVaDanhDauStaffOnline() {
        Jwt jwt = new Jwt(
                "valid-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"),
                Map.of("sub", "200"));
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "200",
                null,
                List.of(new SimpleGrantedAuthority("CHAT_SUPPORT_REPLY"), new SimpleGrantedAuthority("CHAT_SUPPORT_READ")));

        when(customJwtDecoder.decode("valid-token")).thenReturn(jwt);
        when(jwtAuthenticationConverter.convert(jwt)).thenReturn(auth);

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setSessionId("sess-1");
        accessor.setNativeHeader("Authorization", "Bearer valid-token");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);

        assertThat(result).isNotNull();
        assertThat(accessor.getUser()).isSameAs(auth);
        verify(chatPresenceService).markStaffConnected(200L, "sess-1");
    }

    @Test
    @DisplayName("CONNECT thiếu Authorization Bearer token phải ném AccessDeniedException")
    void preSend_connectThieuHeaderAuthorization_nemAccessDenied() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setSessionId("sess-2");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Authorization Bearer");
    }

    @Test
    @DisplayName("SUBSCRIBE hàng chờ /topic/chat/queue không có quyền CHAT_SUPPORT_READ phải bị chặn")
    void preSend_subscribeHangChoKhongCoQuyenSupport_nemAccessDenied() {
        UsernamePasswordAuthenticationToken customerAuth = new UsernamePasswordAuthenticationToken(
                "100", null, List.of(new SimpleGrantedAuthority("CHAT_SELF")));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setUser(customerAuth);
        accessor.setDestination("/topic/chat/queue");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("SUBSCRIBE hội thoại của khách khác phải bị chặn chống IDOR")
    void preSend_subscribeHoiThoaiKhachKhac_nemAccessDeniedChongIdor() {
        UsernamePasswordAuthenticationToken customer2Auth = new UsernamePasswordAuthenticationToken(
                "101", null, List.of(new SimpleGrantedAuthority("CHAT_SELF")));

        User owner = new User();
        owner.setId(100L);
        ChatConversation conv = new ChatConversation();
        conv.setId(55L);
        conv.setCustomer(owner);
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(55L)).thenReturn(Optional.of(conv));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setUser(customer2Auth);
        accessor.setDestination("/topic/chat/conversations/55");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("SUBSCRIBE hội thoại của chính mình được cho phép")
    void preSend_subscribeHoiThoaiCuaChinhMinh_choPhepCustomer() {
        UsernamePasswordAuthenticationToken customerAuth = new UsernamePasswordAuthenticationToken(
                "100", null, List.of(new SimpleGrantedAuthority("CHAT_SELF")));

        User owner = new User();
        owner.setId(100L);
        ChatConversation conv = new ChatConversation();
        conv.setId(55L);
        conv.setCustomer(owner);
        when(conversationRepository.findDetailByIdAndIsDeletedFalse(55L)).thenReturn(Optional.of(conv));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setUser(customerAuth);
        accessor.setDestination("/topic/chat/conversations/55");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isSameAs(message);
    }

    @Test
    @DisplayName("SUBSCRIBE hội thoại bất kỳ với quyền CHAT_SUPPORT_READ được cho phép trực tiếp")
    void preSend_subscribeHoiThoaiCoQuyenSupport_choPhepStaff() {
        UsernamePasswordAuthenticationToken staffAuth = new UsernamePasswordAuthenticationToken(
                "200", null, List.of(new SimpleGrantedAuthority("CHAT_SUPPORT_READ")));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setUser(staffAuth);
        accessor.setDestination("/topic/chat/conversations/55");
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isSameAs(message);
        verify(conversationRepository, never()).findDetailByIdAndIsDeletedFalse(55L);
    }
}
