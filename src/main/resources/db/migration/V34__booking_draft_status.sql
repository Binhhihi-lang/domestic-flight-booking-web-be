-- Phương án A: tách bản nháp ở bước hành khách thành trạng thái DRAFT riêng.
-- Đơn nháp KHÔNG giữ ghế và KHÔNG chạy đồng hồ 15 phút; chỉ chuyển PENDING_PAYMENT
-- khi khách bấm "Giữ chỗ và thanh toán" ở bước xem lại.
ALTER TABLE bookings DROP CONSTRAINT bookings_status_check;
ALTER TABLE bookings ADD CONSTRAINT bookings_status_check
    CHECK (status IN ('DRAFT', 'PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'EXPIRED'));

-- Dữ liệu cũ: đơn PENDING_PAYMENT chưa có hạn thanh toán chính là bản nháp theo nghĩa mới.
UPDATE bookings
SET status = 'DRAFT'
WHERE status = 'PENDING_PAYMENT'
  AND payment_expires_at IS NULL;

-- Job dọn nháp chạy theo (status, updated_at); job hết hạn thanh toán chạy theo (status, payment_expires_at).
CREATE INDEX idx_bookings_status_updated_at ON bookings (status, updated_at);
CREATE INDEX idx_bookings_status_payment_expires ON bookings (status, payment_expires_at);
-- Tìm bản nháp hiện hành của một khách để ghi đè thay vì tạo thêm dòng mới.
CREATE INDEX idx_bookings_user_status ON bookings (user_id, status);
