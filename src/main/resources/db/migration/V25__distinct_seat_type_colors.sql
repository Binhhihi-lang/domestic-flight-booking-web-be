-- Tách biệt hẳn bảng màu các loại ghế để người dùng dễ phân biệt trực quan trên sơ đồ ghế
UPDATE seat_types SET color_hex = '#20C4B4', updated_at = now() WHERE seat_type_code = 'ECO';
UPDATE seat_types SET color_hex = '#2D9CDB', updated_at = now() WHERE seat_type_code = 'ECO_WIN';
UPDATE seat_types SET color_hex = '#F5B700', updated_at = now() WHERE seat_type_code = 'ECO_AIS';
UPDATE seat_types SET color_hex = '#FF6B35', updated_at = now() WHERE seat_type_code = 'ECO_FRONT';
UPDATE seat_types SET color_hex = '#E63946', updated_at = now() WHERE seat_type_code = 'ECO_EXIT';
UPDATE seat_types SET color_hex = '#F04E8A', updated_at = now() WHERE seat_type_code = 'PREM_ECO';
UPDATE seat_types SET color_hex = '#1E40AF', updated_at = now() WHERE seat_type_code = 'BUS';
