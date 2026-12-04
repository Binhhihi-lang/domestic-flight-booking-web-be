package com.example.domesticflightbookingwebbackend.entity;

/** Trạng thái vòng đời của một cuộc hội thoại hỗ trợ khách hàng. */
public enum ChatConversationStatus {
    /** Đang chờ nhân viên tiếp nhận (khi không có ai online hoặc bị trả về hàng chờ). */
    WAITING,
    /** Đã có nhân viên/admin phụ trách và đang trao đổi. */
    OPEN,
    /** Đã kết thúc hỗ trợ. */
    CLOSED
}
