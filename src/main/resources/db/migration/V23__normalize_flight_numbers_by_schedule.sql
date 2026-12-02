-- =====================================================================
-- V23__normalize_flight_numbers_by_schedule.sql
--
-- Chuẩn hoá lại số hiệu chuyến bay lần cuối: số hiệu gắn với MỘT LỊCH BAY
-- (hãng + tuyến + giờ cất cánh), không reset theo năm. Vì vậy cùng một chuyến
-- 08:00 HAN-SGN luôn có cùng định danh ở mọi ngày/năm, chỉ khác hậu tố ngày;
-- các khung giờ khác nhau bắt buộc có số hiệu khác nhau.
--
-- Chạy sau V21 (V21 đánh số theo năm; V23 đánh số lại trên toàn lịch bay).
-- =====================================================================
WITH schedules AS (
    SELECT f.airline_id,
           f.departure_airport_id AS dep,
           f.arrival_airport_id   AS arr,
           f.scheduled_departure::time AS dep_time
    FROM flights f
    WHERE f.is_deleted = false
    GROUP BY 1, 2, 3, 4
),
numbered AS (
    SELECT airline_id, dep, arr, dep_time,
           row_number() OVER (
               PARTITION BY airline_id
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
  AND f.departure_airport_id = n.dep
  AND f.arrival_airport_id = n.arr
  AND f.scheduled_departure::time = n.dep_time;
