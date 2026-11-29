-- Thêm loại thông báo BOOKING_EXPIRED: báo khách khi đơn chờ thanh toán đã hết hạn giữ chỗ 15 phút.
ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check CHECK (type IN (
    'FLIGHT_SCHEDULE_CHANGED',
    'FLIGHT_DELAYED',
    'FLIGHT_CANCELLED',
    'BOOKING_PAYMENT_EXPIRING',
    'BOOKING_EXPIRED',
    'BOOKING_CONFIRMED',
    'BOOKING_CANCELLED',
    'ETICKET_ISSUED',
    'VOUCHER_ASSIGNED',
    'VOUCHER_EXPIRING'
));
