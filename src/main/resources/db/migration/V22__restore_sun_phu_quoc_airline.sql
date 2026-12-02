-- =====================================================================
-- V22__restore_sun_phu_quoc_airline.sql
--
-- Hãng Sun PhuQuoc Airways (mã 9G) từng bị xoá mềm trước khi đổi mã hãng.
-- Migration này khôi phục lại để hệ thống có đủ 5 hãng hàng không nội địa.
-- Giữ nguyên tên hãng và logo_url người dùng đã cấu hình.
-- =====================================================================

UPDATE airlines
SET is_deleted = false,
    deleted_at = NULL,
    is_active  = true,
    updated_at = now()
WHERE id = (
    SELECT deleted.id
    FROM airlines deleted
    WHERE deleted.airline_code = '9G'
      AND deleted.is_deleted = true
      AND NOT EXISTS (
          SELECT 1
          FROM airlines active
          WHERE active.airline_code = '9G'
            AND active.is_deleted = false
      )
    ORDER BY deleted.id
    LIMIT 1
);

-- Phòng trường hợp bản ghi đã bị xoá cứng hoàn toàn.
INSERT INTO airlines (airline_code, airline_name, country, is_active, is_deleted)
SELECT '9G', 'Sun PhuQuoc Airways', 'Việt Nam', true, false
WHERE NOT EXISTS (
    SELECT 1 FROM airlines WHERE airline_code = '9G' AND is_deleted = false
);
