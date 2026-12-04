-- Thêm 2 loại thông báo in-app cho hệ thống Chat Realtime:
-- 1. CHAT_MESSAGE: thông báo khi khách nhắn tin (tới Admin / Staff phụ trách) và khi Admin/Staff trả lời (tới khách).
-- 2. CHAT_CONVERSATION_ASSIGNED: thông báo khi Admin chuyển tiếp/phân công hội thoại hỗ trợ cho nhân viên.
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
    'VOUCHER_EXPIRING',
    'CHAT_MESSAGE',
    'CHAT_CONVERSATION_ASSIGNED'
));
