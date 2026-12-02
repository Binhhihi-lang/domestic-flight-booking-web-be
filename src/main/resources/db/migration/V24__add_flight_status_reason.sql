-- Thêm cột lý do thay đổi trạng thái vận hành chuyến bay (DELAYED / CANCELLED)
ALTER TABLE flights ADD COLUMN IF NOT EXISTS status_reason VARCHAR(500);
