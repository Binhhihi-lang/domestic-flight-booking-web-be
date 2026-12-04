-- =====================================================================
-- V26__sample_flight_operation_scenarios.sql
-- Dữ liệu mẫu để kiểm thử nghiệp vụ vận hành chuyến bay (hãng Vietnam Airlines — VNA).
-- Số hiệu mẫu có dạng VNA901xx_yyyyMMdd (xx = mã kịch bản bên dưới) để dễ tìm / dễ dọn.
--
--  Mã     Kịch bản
--  90101  Lấp đầy 50%                        — chưa đủ điều kiện mở chuyến bổ sung
--  90102  Lấp đầy 80%                        — chưa đủ điều kiện
--  90103  Lấp đầy 94%                        — sát ngưỡng, CHƯA đủ (cần >= 95%)
--  90104  Lấp đầy 95%                        — vừa đủ ngưỡng, được mở chuyến bổ sung
--  90105  Lấp đầy 98%                        — sắp hết chỗ
--  90106  Hết chỗ 100%                       — đã có chuyến bổ sung 90107
--  90107  Chuyến bổ sung của 90106           — khác số hiệu, cùng ngày/chặng/hãng, lấp đầy 30%
--  90108  Lấp đầy 96%                        — đã có 2 chuyến bổ sung 90109, 90110
--  90111  DRAFT, chưa có bảng giá & ghế      — chưa thể mở bán
--  90112  DRAFT, đã có bảng giá, chưa sinh ghế — sẵn sàng bấm Mở bán
--  90113  DELAYED đang mở bán (lấp đầy 70%)
--  90114  BOARDING đang mở bán (lấp đầy 85%)
--  90115  DEPARTED (đã tự đóng bán)
--  90116  CANCELLED (đã đóng bán)
--  90117  ARRIVED (chuyến hôm qua)
--  90118  SCHEDULED nhưng ĐÓNG BÁN, lấp đầy 97% — không được mở bổ sung / đổi trạng thái
--  90119  Bảng giá chia 40 tuần liên tiếp    — thử bộ lọc theo khoảng thời gian & popup trùng khoảng
--  90120  Bảng giá theo 3 mức giá theo thời điểm (khuyến mại ngắn hạn → thường → cao điểm)
--
-- Migration an toàn: không có hãng VNA / tàu bay có sơ đồ ghế / sân bay HAN-SGN-DAD thì bỏ qua,
-- và không chạy lại nếu dữ liệu mẫu đã tồn tại.
-- =====================================================================

DO $$
DECLARE
    v_airline_id  BIGINT;
    v_aircraft_id BIGINT;
    v_han         BIGINT;
    v_sgn         BIGINT;
    v_dad         BIGINT;
    v_class_ids   BIGINT[];
    v_dep_id      BIGINT;
    v_arr_id      BIGINT;
    v_parent_id   BIGINT;
    v_flight_id   BIGINT;
    v_dep_ts      TIMESTAMPTZ;
    v_day         DATE;
    v_full_no     TEXT;
    r             RECORD;
    i             INT;
    k             INT;
BEGIN
    SELECT id INTO v_airline_id FROM airlines WHERE airline_code = 'VNA' AND is_deleted = false LIMIT 1;
    SELECT id INTO v_han FROM airports WHERE airport_code = 'HAN' AND is_deleted = false LIMIT 1;
    SELECT id INTO v_sgn FROM airports WHERE airport_code = 'SGN' AND is_deleted = false LIMIT 1;
    SELECT id INTO v_dad FROM airports WHERE airport_code = 'DAD' AND is_deleted = false LIMIT 1;

    -- Tàu bay của VNA đã có sơ đồ ghế khớp sức chứa
    SELECT ac.id INTO v_aircraft_id
    FROM aircrafts ac
    WHERE split_part(ac.aircraft_code, '-', 1) = 'VNA'
      AND ac.is_deleted = false
      AND ac.is_active = true
      AND (SELECT COUNT(*) FROM aircraft_seats s WHERE s.aircraft_id = ac.id) = ac.seat_capacity
    ORDER BY ac.id
    LIMIT 1;

    IF v_airline_id IS NULL OR v_aircraft_id IS NULL OR v_han IS NULL OR v_sgn IS NULL OR v_dad IS NULL THEN
        RAISE NOTICE 'V26: thiếu hãng VNA / tàu bay có sơ đồ ghế / sân bay HAN-SGN-DAD — bỏ qua dữ liệu mẫu';
        RETURN;
    END IF;

    IF EXISTS (SELECT 1 FROM flights WHERE flight_number LIKE 'VNA901__\_%' AND is_deleted = false) THEN
        RAISE NOTICE 'V26: dữ liệu mẫu chuyến bay vận hành đã tồn tại — bỏ qua';
        RETURN;
    END IF;

    -- Tối đa 3 hạng vé đang hoạt động của hãng VNA (ưu tiên khoang phổ thông)
    SELECT ARRAY(
        SELECT fc.id FROM fare_classes fc
        WHERE fc.airline_id = v_airline_id AND fc.is_deleted = false AND fc.is_active = true
        ORDER BY (fc.seat_class = 'ECONOMY') DESC, fc.id
        LIMIT 3) INTO v_class_ids;

    FOR r IN
        SELECT * FROM (VALUES
            (1,  '90101', NULL,    3,  360, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   50,   'ALL',    NULL),
            (2,  '90102', NULL,    3,  420, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   80,   'ALL',    NULL),
            (3,  '90103', NULL,    3,  480, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   94,   'ALL',    NULL),
            (4,  '90104', NULL,    3,  540, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   95,   'ALL',    NULL),
            (5,  '90105', NULL,    4,  360,  80, 'SGN', 'DAD', 'SCHEDULED', 'OPEN',   98,   'ALL',    NULL),
            (6,  '90106', NULL,    4,  480,  80, 'SGN', 'DAD', 'SCHEDULED', 'OPEN',   100,  'ALL',    NULL),
            (7,  '90107', '90106', 4,  780,  80, 'SGN', 'DAD', 'SCHEDULED', 'OPEN',   30,   'ALL',    NULL),
            (8,  '90108', NULL,    5,  360,  80, 'DAD', 'HAN', 'SCHEDULED', 'OPEN',   96,   'ALL',    NULL),
            (9,  '90109', '90108', 5,  600,  80, 'DAD', 'HAN', 'SCHEDULED', 'OPEN',   40,   'ALL',    NULL),
            (10, '90110', '90108', 5,  840,  80, 'DAD', 'HAN', 'SCHEDULED', 'OPEN',   20,   'ALL',    NULL),
            (11, '90111', NULL,    6,  360, 125, 'HAN', 'SGN', 'DRAFT',     'CLOSED', NULL, 'NONE',   NULL),
            (12, '90112', NULL,    6,  480, 125, 'HAN', 'SGN', 'DRAFT',     'CLOSED', NULL, 'ALL',    NULL),
            (13, '90113', NULL,    1,  420, 125, 'HAN', 'SGN', 'DELAYED',   'OPEN',   70,   'ALL',    'Chậm chuyến do thời tiết xấu (dữ liệu mẫu)'),
            (14, '90114', NULL,    0, 1080, 125, 'HAN', 'SGN', 'BOARDING',  'OPEN',   85,   'ALL',    NULL),
            (15, '90115', NULL,    0,  360, 125, 'HAN', 'SGN', 'DEPARTED',  'CLOSED', 88,   'ALL',    NULL),
            (16, '90116', NULL,    3,  900, 125, 'HAN', 'SGN', 'CANCELLED', 'CLOSED', 40,   'ALL',    'Hủy chuyến do điều chỉnh khai thác (dữ liệu mẫu)'),
            (17, '90117', NULL,   -1,  360, 125, 'HAN', 'SGN', 'ARRIVED',   'CLOSED', 92,   'ALL',    NULL),
            (18, '90118', NULL,    7,  360, 125, 'HAN', 'SGN', 'SCHEDULED', 'CLOSED', 97,   'ALL',    NULL),
            (19, '90119', NULL,   35,  600, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   5,    'WEEKLY', NULL),
            (20, '90120', NULL,   20,  660, 125, 'HAN', 'SGN', 'SCHEDULED', 'OPEN',   10,   'TIERED', NULL)
        ) AS s(seq, no, parent_no, day_off, dep_min, dur_min, dep_code, arr_code,
               op_status, sales_status, occ_pct, fare_mode, reason)
        ORDER BY seq
    LOOP
        v_day := CURRENT_DATE + r.day_off;
        v_full_no := 'VNA' || r.no || '_' || to_char(v_day, 'YYYYMMDD');
        v_dep_id := CASE r.dep_code WHEN 'HAN' THEN v_han WHEN 'SGN' THEN v_sgn ELSE v_dad END;
        v_arr_id := CASE r.arr_code WHEN 'HAN' THEN v_han WHEN 'SGN' THEN v_sgn ELSE v_dad END;
        v_dep_ts := (v_day::timestamp + (r.dep_min || ' minutes')::interval)::timestamptz;

        v_parent_id := NULL;
        IF r.parent_no IS NOT NULL THEN
            SELECT id INTO v_parent_id FROM flights
            WHERE flight_number = 'VNA' || r.parent_no || '_' || to_char(v_day, 'YYYYMMDD')
              AND is_deleted = false
            LIMIT 1;
        END IF;

        INSERT INTO flights (
            flight_number, airline_id, aircraft_id, departure_airport_id, arrival_airport_id,
            scheduled_departure, scheduled_arrival, operation_status, sales_status,
            status_reason, parent_flight_id, is_deleted, created_at, updated_at)
        VALUES (
            v_full_no, v_airline_id, v_aircraft_id, v_dep_id, v_arr_id,
            v_dep_ts, v_dep_ts + (r.dur_min || ' minutes')::interval, r.op_status, r.sales_status,
            r.reason, v_parent_id, false, now(), now())
        RETURNING id INTO v_flight_id;

        -- ===== Tồn ghế: lấp đầy theo tỷ lệ occ_pct (BOOKED) =====
        IF r.occ_pct IS NOT NULL THEN
            INSERT INTO flight_seats (flight_id, aircraft_seat_id, seat_code, status, seat_surcharge, version)
            SELECT v_flight_id, x.id, x.seat_row::text || x.seat_column,
                   CASE WHEN x.rn <= CEIL(x.total * r.occ_pct / 100.0) THEN 'BOOKED' ELSE 'AVAILABLE' END,
                   x.surcharge, 0
            FROM (
                SELECT acs.id, acs.seat_row, acs.seat_column, st.surcharge,
                       ROW_NUMBER() OVER (ORDER BY acs.id) AS rn,
                       COUNT(*) OVER () AS total
                FROM aircraft_seats acs
                JOIN seat_types st ON st.id = acs.seat_type_id
                WHERE acs.aircraft_id = v_aircraft_id
            ) x;
        END IF;

        -- ===== Bảng giá =====
        IF r.fare_mode <> 'NONE' AND COALESCE(array_length(v_class_ids, 1), 0) > 0 THEN
            FOR k IN 1..array_length(v_class_ids, 1) LOOP
                IF r.fare_mode = 'WEEKLY' AND k = 1 THEN
                    -- 40 tuần liên tiếp, giá tăng dần theo tuần
                    FOR i IN 0..39 LOOP
                        INSERT INTO flight_fares (flight_id, fare_class_id, base_fare, tax_fee, currency,
                                                  effective_from, effective_to, created_at)
                        VALUES (v_flight_id, v_class_ids[k], 1100000 + i * 20000, 160000, 'VND',
                                (CURRENT_DATE - 28 + i * 7)::timestamptz,
                                (CURRENT_DATE - 28 + (i + 1) * 7)::timestamptz, now());
                    END LOOP;
                ELSIF r.fare_mode = 'TIERED' AND k = 1 THEN
                    INSERT INTO flight_fares (flight_id, fare_class_id, base_fare, tax_fee, currency,
                                              effective_from, effective_to, created_at) VALUES
                        (v_flight_id, v_class_ids[k],  890000, 160000, 'VND', (CURRENT_DATE - 30)::timestamptz, (CURRENT_DATE + 3)::timestamptz, now()),
                        (v_flight_id, v_class_ids[k], 1250000, 160000, 'VND', (CURRENT_DATE + 3)::timestamptz,  (CURRENT_DATE + 10)::timestamptz, now()),
                        (v_flight_id, v_class_ids[k], 1790000, 160000, 'VND', (CURRENT_DATE + 10)::timestamptz, NULL, now());
                ELSE
                    INSERT INTO flight_fares (flight_id, fare_class_id, base_fare, tax_fee, currency,
                                              effective_from, effective_to, created_at)
                    VALUES (v_flight_id, v_class_ids[k], 1100000 + (k - 1) * 350000, 160000, 'VND',
                            (CURRENT_DATE - 30)::timestamptz, NULL, now());
                END IF;
            END LOOP;
        END IF;
    END LOOP;
END $$;
