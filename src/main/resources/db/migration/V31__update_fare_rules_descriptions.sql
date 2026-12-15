-- =====================================================================
-- V31__update_fare_rules_descriptions.sql
-- Cập nhật mô tả chính sách hoàn vé (fare_rules.description) rõ ràng,
-- dễ hiểu cho khách hàng thay cho chuỗi mặc định chung chung trước đây.
-- Chỉ cập nhật các bản ghi đang dùng mô tả mặc định hoặc để trống,
-- không ghi đè mô tả đã được quản trị viên tùy chỉnh.
-- =====================================================================

UPDATE fare_rules
SET description = CASE
        WHEN is_refundable = false THEN
            'Vé hạng tiết kiệm không hỗ trợ hoàn tiền sau khi đã xuất vé.'
        WHEN refund_percent >= 100 THEN
            'Hoàn 100% giá vé khi yêu cầu trước giờ khởi hành tối thiểu '
                || refund_min_hours_before_departure
                || ' giờ. Liên hệ đại lý để được hỗ trợ hoàn vé.'
        ELSE
            'Hoàn '
                || trim(trailing '.' from trim(trailing '0' from refund_percent::text))
                || '% giá vé khi yêu cầu trước giờ khởi hành tối thiểu '
                || refund_min_hours_before_departure
                || ' giờ. Liên hệ đại lý để được hỗ trợ hoàn vé.'
    END,
    updated_at = now()
WHERE description IS NULL
   OR btrim(description) = ''
   OR btrim(description) = 'Chính sách hoàn vé mặc định';
