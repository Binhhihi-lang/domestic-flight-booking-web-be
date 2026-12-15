package com.example.domesticflightbookingwebbackend.entity;

/** Trạng thái booking. */
public enum BookingStatus {
    /** Bản nháp ở bước nhập hành khách — chưa giữ ghế, chưa chạy đồng hồ thanh toán. */
    DRAFT,
    PENDING_PAYMENT,
    CONFIRMED,
    CANCELLED,
    EXPIRED,
}