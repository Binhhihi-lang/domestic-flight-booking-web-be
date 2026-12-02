-- =====================================================================
-- V21__normalize_airline_codes_and_flight_numbers.sql
--
-- 1. Đổi mã hãng:
--      VN  -> VNA  (Vietnam Airlines)
--      BL  -> 9G   (Sun PhuQuoc Airways)
--    KHÔNG đụng tới tên hãng và logo_url mà người dùng đã cấu hình.
-- 2. Đồng bộ tiền tố mã hạng vé và mã tàu bay theo mã hãng mới
--    (VN_ECON_SAVER -> VNA_ECON_SAVER, BL-A320-01 -> 9G-A320-01).
-- 3. Chuẩn hoá số hiệu chuyến bay đã có về quy ước
--    <mã hãng><STT trong năm>_<yyyyMMdd> (ví dụ 9G401_20260701).
--    STT đánh theo thứ tự giờ khởi hành trong năm của từng hãng.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Mã hãng
-- ---------------------------------------------------------------------
UPDATE airlines SET airline_code = 'VNA' WHERE airline_code = 'VN';
UPDATE airlines SET airline_code = '9G'  WHERE airline_code = 'BL';

-- ---------------------------------------------------------------------
-- 2. Tiền tố mã hạng vé và mã tàu bay
-- ---------------------------------------------------------------------
UPDATE fare_classes
SET fare_class_code = 'VNA' || substring(fare_class_code FROM 3),
    updated_at      = now()
WHERE left(fare_class_code, 3) = 'VN_';

UPDATE fare_classes
SET fare_class_code = '9G' || substring(fare_class_code FROM 3),
    updated_at      = now()
WHERE left(fare_class_code, 3) = 'BL_';

UPDATE aircrafts
SET aircraft_code = 'VNA' || substring(aircraft_code FROM 3)
WHERE left(aircraft_code, 3) = 'VN-';

UPDATE aircrafts
SET aircraft_code = '9G' || substring(aircraft_code FROM 3)
WHERE left(aircraft_code, 3) = 'BL-';

-- ---------------------------------------------------------------------
-- 3. Chuẩn hoá số hiệu chuyến bay đang hoạt động (bản ghi đã xoá mềm giữ nguyên)
--
--    Số hiệu gắn với một "lịch bay" = hãng + tuyến + giờ cất cánh, nên mọi
--    chuyến cùng lịch (khác ngày) dùng chung định danh, chỉ khác hậu tố ngày.
--    Các khung giờ khác nhau bắt buộc có số hiệu khác nhau.
-- ---------------------------------------------------------------------
WITH schedules AS (
    SELECT f.airline_id,
           date_part('year', f.scheduled_departure) AS yr,
           f.departure_airport_id                   AS dep,
           f.arrival_airport_id                     AS arr,
           f.scheduled_departure::time              AS dep_time
    FROM flights f
    WHERE f.is_deleted = false
    GROUP BY 1, 2, 3, 4, 5
),
numbered AS (
    SELECT airline_id, yr, dep, arr, dep_time,
           row_number() OVER (
               PARTITION BY airline_id, yr
               ORDER BY dep_time, dep, arr
           ) AS seq
    FROM schedules
)
UPDATE flights f
SET flight_number = a.airline_code || n.seq::text || '_'
                    || to_char(f.scheduled_departure, 'YYYYMMDD'),
    updated_at    = now()
FROM numbered n
JOIN airlines a ON a.id = n.airline_id
WHERE f.is_deleted = false
  AND f.airline_id = n.airline_id
  AND date_part('year', f.scheduled_departure) = n.yr
  AND f.departure_airport_id = n.dep
  AND f.arrival_airport_id = n.arr
  AND f.scheduled_departure::time = n.dep_time;
