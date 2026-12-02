package com.example.domesticflightbookingwebbackend.dto.response.chat;

/** Trạng thái trực tuyến của đội ngũ hỗ trợ phát qua {@code /topic/chat/presence} và {@code GET /api/chat/presence}. */
public record ChatPresenceResponse(
        int onlineStaffCount,
        Boolean isSupportOnline,
        boolean supportOnline
) {
    public static ChatPresenceResponse of(int onlineStaffCount) {
        int safeCount = Math.max(0, onlineStaffCount);
        boolean online = safeCount > 0;
        return new ChatPresenceResponse(safeCount, online, online);
    }
}
