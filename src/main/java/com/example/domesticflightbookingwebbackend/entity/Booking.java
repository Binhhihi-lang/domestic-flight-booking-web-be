package com.example.domesticflightbookingwebbackend.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Một lần đặt vé của khách (một chiều hoặc khứ hồi). booking_code chính là PNR. */
@Getter
@Setter
@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_code", nullable = false, length = 30, unique = true)
    private String bookingCode;

    /** Mã đơn hàng công khai chống đoán ID tuần tự (định dạng DH + timestamp ms). */
    @Column(name = "order_code", nullable = false, length = 30, unique = true)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "trip_type", nullable = false, length = 12)
    private TripType tripType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status = BookingStatus.DRAFT;

    /** Tổng giá vé gốc (đã gồm thuế phí, trước giảm). */
    @Column(name = "fare_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal fareAmount = BigDecimal.ZERO;

    @Column(name = "promotion_discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal promotionDiscountAmount = BigDecimal.ZERO;

    @Column(name = "voucher_discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal voucherDiscountAmount = BigDecimal.ZERO;

    @Column(name = "seat_surcharge_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal seatSurchargeAmount = BigDecimal.ZERO;

    @Column(name = "baggage_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal baggageAmount = BigDecimal.ZERO;

    /** = fare_amount − promotion_discount − voucher_discount + seat_surcharge + baggage. */
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "VND";

    /**
     * Hạn thanh toán / giữ ghế. {@code NULL} khi đơn còn là bản nháp ở bước hành khách;
     * chỉ đặt {@code now + 15 phút} ở lần giữ ghế đầu tiên ("Giữ chỗ và thanh toán").
     */
    @Column(name = "payment_expires_at")
    private LocalDateTime paymentExpiresAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    /**
     * Bắt đầu cửa sổ giữ chỗ & thanh toán: bản nháp chuyển sang {@code PENDING_PAYMENT},
     * đồng hồ 15 phút được đặt một lần duy nhất (gọi lặp lại không đổi mốc hết hạn).
     */
    public void startPaymentWindow(LocalDateTime now, int minutes) {
        if (status == BookingStatus.DRAFT) {
            status = BookingStatus.PENDING_PAYMENT;
        }
        if (paymentExpiresAt == null) {
            paymentExpiresAt = now.plusMinutes(minutes);
        }
        updatedAt = now;
    }
}
