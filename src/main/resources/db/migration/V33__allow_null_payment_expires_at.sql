-- payment_expires_at chỉ bắt đầu khi khách xác nhận "Giữ chỗ và thanh toán" (lần giữ ghế đầu tiên).
-- Đơn nháp tạo ở bước nhập hành khách để NULL, tránh khởi động đồng hồ 15 phút quá sớm.
ALTER TABLE bookings ALTER COLUMN payment_expires_at DROP NOT NULL;
