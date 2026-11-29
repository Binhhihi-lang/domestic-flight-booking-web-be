# ĐẶC TẢ USE CASE — PHASE 2: QUẢN LÝ CHUYẾN BAY, GIÁ VÉ & TỒN GHẾ (FLIGHT & FARE)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phiên bản:** v2.2 (Bản chuẩn hóa thiết kế hệ thống)  
**Phạm vi Phase 2:** Flight Management, Flight Search (One-way & Round-trip), Fare Class Management, Fare Rule Management, Baggage Option Management, Flight Fare Pricing, Flight Seat Inventory & Seat Map.

---

## 1. Mô hình Nghiệp vụ Cốt lõi Phase 2

### 1.1 Phân tách Khái niệm Định giá & Tồn ghế
- **`FareClass` (Hạng vé / Loại vé):** Danh mục các hạng vé của từng hãng hàng không (ví dụ: `VN_ECON_LITE`, `VN_ECON_CLASSIC`, `VN_BIZ_FLEX`), gắn với một khoang ghế (`ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`).
- **`FareRule` (Quy định hoàn vé theo Version):** Quy định chính sách hoàn vé (`is_refundable`, `refund_min_hours_before_departure`, `refund_percent`, `description`, `effective_from`) của một `FareClass`, được quản lý theo số phiên bản (`version` tự động tăng) để bảo toàn dữ liệu lịch sử khi chụp vào đơn đặt vé.
- **`BaggageOption` (Gói hành lý ký gửi mua thêm):** Danh mục gói hành lý theo hãng hàng không (`name`, `weight_kg`, `price`).
- **`FlightFare` (Bảng giá theo chuyến bay):** Giá bán áp dụng cho một `FareClass` trên một `Flight` cụ thể trong khoảng thời gian hiệu lực (`effective_from` → `effective_to`). Bảng chỉ lưu giá gốc của hành khách **Người lớn (`ADULT`)** gồm `base_fare` và `tax_fee` (giá trọn gói = `base_fare + tax_fee`); hệ thống tự động suy diễn giá **Trẻ em (`CHILD` = 75%)** và **Em bé (`INFANT` = 10%)**.
- **`FlightSeat` (Tồn ghế theo chuyến bay):** Bản sao ghế vật lý của chuyến bay được sinh từ sơ đồ ghế tàu bay (`aircraft_seats`), quản lý trạng thái ghế độc lập trên từng chuyến (`AVAILABLE`, `HOLD`, `BOOKED`, `BLOCKED`) kèm khóa lạc quan (`version`).

### 1.2 Hai Trục Trạng thái Độc lập của Chuyến bay (`Flight`)
1. **Trạng thái Vận hành (`operation_status`):**
   - `DRAFT`: Chuyến bay mới tạo, đang cấu hình giá và tồn ghế.
   - `SCHEDULED`: Chuyến bay đã lên lịch chính thức.
   - `BOARDING`: Đang làm thủ tục lên tàu bay.
   - `DELAYED`: Chuyến bay bị hoãn giờ khởi hành.
   - `DEPARTED`: Tàu bay đã cất cánh.
   - `ARRIVED`: Tàu bay đã hạ cánh.
   - `CANCELLED`: Chuyến bay bị hủy bỏ.
2. **Trạng thái Mở bán (`sales_status`):**
   - `CLOSED`: Không cho phép khách hàng tạo Booking mới.
   - `OPEN`: Đang mở bán, cho phép khách hàng tìm kiếm và đặt vé.

---

## 2. Danh mục Use Case (Use Case Catalogue — Phase 2)

| STT | Mã UC | Tên Use Case | Tác nhân (Actor) | Mô tả tóm tắt |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `FLT-01` | View Flight List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách chuyến bay theo vùng quyền (Public hoặc Quản trị). |
| 2 | `FLT-02` | View Flight Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem chi tiết chuyến bay, bảng giá các hạng vé và thông tin vận hành. |
| 3 | `FLT-03` | Create Flight | ADMIN / STAFF | Tạo chuyến bay mới (hỗ trợ cả chuyến bay thường và chuyến bay bổ sung). |
| 4 | `FLT-04` | Update Flight | ADMIN / STAFF | Cập nhật thông tin lịch bay và tàu bay trong phạm vi quy tắc toàn vẹn. |
| 5 | `FLT-05` | Transition Flight Status | ADMIN / STAFF | Chuyển trạng thái vận hành (`operation_status`) của chuyến bay. |
| 6 | `FLT-06` | Open / Close Flight Sale | ADMIN / STAFF | Mở bán (`OPEN`) hoặc đóng bán (`CLOSED`) vé cho chuyến bay. |
| 7 | `FLT-07` | Soft Delete Flight | ADMIN / STAFF | Xóa mềm chuyến bay chưa phát sinh đặt chỗ. |
| 8 | `SRCH-01` | Search One-way Flight | GUEST / CUSTOMER | Tìm kiếm chuyến bay thẳng một chiều theo tuyến, ngày bay và số khách. |
| 9 | `SRCH-02` | Search Round-trip Flight | GUEST / CUSTOMER | Tìm kiếm chuyến bay khứ hồi gồm hai danh sách chiều đi và chiều về độc lập. |
| 10 | `FCL-01` | View Fare Class List | STAFF / ADMIN | Xem danh sách hạng vé của các hãng hàng không. |
| 11 | `FCL-02` | View Fare Class Detail | STAFF / ADMIN | Xem chi tiết thông tin một hạng vé. |
| 12 | `FCL-03` | Create Fare Class | ADMIN | Tạo mới hạng vé cho một hãng hàng không. |
| 13 | `FCL-04` | Update Fare Class | ADMIN | Cập nhật thông tin hạng vé và bật/tắt trạng thái hoạt động. |
| 14 | `FCL-05` | Soft Delete Fare Class | ADMIN | Xóa mềm hạng vé chưa phát sinh giá chuyến hoặc đặt chỗ. |
| 15 | `FRL-01` | View Fare Rule List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách quy định hoàn vé (công khai hoặc quản trị). |
| 16 | `FRL-02` | View Fare Rule Detail | STAFF / ADMIN | Xem chi tiết một phiên bản quy định hoàn vé. |
| 17 | `FRL-03` | Create Fare Rule | ADMIN | Tạo phiên bản (`version`) quy định hoàn vé mới cho một hạng vé. |
| 18 | `FRL-04` | Update Fare Rule | ADMIN | Cập nhật quy định hoàn vé và bật/tắt trạng thái hoạt động. |
| 19 | `FRL-05` | Soft Delete Fare Rule | ADMIN | Xóa mềm quy định hoàn vé chưa được tham chiếu bởi đặt chỗ. |
| 20 | `BAG-01` | View Baggage Option List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh mục gói hành lý ký gửi mua thêm theo hãng bay. |
| 21 | `BAG-02` | View Baggage Option Detail | STAFF / ADMIN | Xem chi tiết một gói hành lý. |
| 22 | `BAG-03` | Create Baggage Option | ADMIN | Tạo mới gói hành lý ký gửi cho hãng hàng không. |
| 23 | `BAG-04` | Update Baggage Option | ADMIN | Cập nhật gói hành lý và bật/tắt trạng thái hoạt động. |
| 24 | `BAG-05` | Soft Delete Baggage Option | ADMIN | Xóa mềm gói hành lý chưa phát sinh giao dịch đặt mua. |
| 25 | `FFR-01` | Configure Flight Fare | ADMIN / STAFF | Thiết lập bảng giá người lớn (`base_fare` + `tax_fee`) cho hạng vé trên chuyến bay. |
| 26 | `FFR-02` | View Flight Fare List & Detail | ADMIN / STAFF | Xem danh sách và chi tiết các mức giá (kèm giá suy diễn trẻ em/em bé) của chuyến bay. |
| 27 | `FFR-03` | Update Flight Fare | ADMIN / STAFF | Cập nhật mức giá và khoảng thời gian hiệu lực của bảng giá chuyến bay. |
| 28 | `FFR-04` | Delete Flight Fare | ADMIN / STAFF | Xóa cấu hình giá chuyến bay khi chưa bị ràng buộc. |
| 29 | `INV-01` | Generate / Save Flight Seat Inventory | ADMIN / STAFF | Khởi tạo hoặc cập nhật tồn ghế (`flight_seats`) cho chuyến bay từ sơ đồ ghế tàu bay. |
| 30 | `INV-02` | View Flight Seat Map | GUEST / CUSTOMER / STAFF / ADMIN | Xem sơ đồ ghế và trạng thái từng ghế trên chuyến bay. |
| 31 | `INV-03` | Block / Unblock Flight Seat | ADMIN / STAFF | Khóa (`BLOCKED`) hoặc mở khóa (`AVAILABLE`) ghế vật lý trên chuyến bay. |

---

## 3. Đặc tả Chi tiết Use Case (Use Case Specifications)

### 3.1 Nhóm Quản lý Chuyến bay & Tìm kiếm (Flight Management & Flight Search)

#### `FLT-01` — View Flight List (Xem danh sách chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-01` |
| **UC Name** | View Flight List |
| **Description** | Cho phép quản trị viên (`STAFF`/`ADMIN`) tra cứu danh sách toàn bộ chuyến bay với bộ lọc đa tiêu chí, hoặc khách hàng xem danh sách chuyến bay đang mở bán. |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Với vùng quản trị (`/api/admin/flights`): Actor đã đăng nhập và có quyền `FLIGHT_READ`. |
| **Post-condition** | 1. Danh sách chuyến bay phù hợp được hiển thị kèm phân trang. |
| **Basic Flow** | 1. Actor mở màn hình **Danh sách chuyến bay**.<br>2. Hệ thống kiểm tra phân vùng truy cập và quyền hạn.<br>3. Hệ thống truy vấn danh sách chuyến bay chưa bị xóa mềm (`is_deleted = false`).<br>4. Hệ thống hiển thị danh sách gồm: Số hiệu (`flight_number`), Hãng bay, Tàu bay, Sân bay đi/đến, Giờ khởi hành/hạ cánh dự kiến, `operation_status` và `sales_status`. |
| **Alternative Flow** | `3a.` Tìm kiếm theo số hiệu chuyến bay (`keyword`).<br>`3b.` Lọc theo Hãng bay (`airline_id`), Sân bay đi (`departure_airport_id`), Sân bay đến (`arrival_airport_id`), Trạng thái vận hành (`operation_status`), Trạng thái mở bán (`sales_status`) và khoảng ngày bay.<br>`3c.` Sắp xếp theo thời gian khởi hành hoặc ngày tạo, chuyển trang. |
| **Exceptional Flow** | `2a.` Không có quyền `FLIGHT_READ` khi gọi API quản trị → Hệ thống từ chối truy cập (HTTP 403). |
| **Priority** | 1 (Critical) |

---

#### `FLT-02` — View Flight Detail (Xem chi tiết chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-02` |
| **UC Name** | View Flight Detail |
| **Description** | Cho phép xem thông tin chi tiết của một chuyến bay, bao gồm thông tin tuyến bay, tàu bay, bảng giá các hạng vé đang hiệu lực và thống kê tồn ghế (kèm danh sách hành khách nếu ở màn quản trị). |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Chuyến bay tồn tại và chưa bị xóa mềm (`is_deleted = false`).<br>2. Với màn quản trị (`/api/admin/flights/{id}`): Actor có quyền `FLIGHT_DETAIL_READ`. |
| **Post-condition** | 1. Thông tin chi tiết chuyến bay được hiển thị đúng phạm vi quyền. |
| **Basic Flow** | 1. Actor chọn một chuyến bay từ danh sách.<br>2. Hệ thống kiểm tra quyền truy cập.<br>3. Hệ thống truy vấn thông tin chuyến bay, danh sách giá hạng vé (`flight_fares`) kèm mức giảm khuyến mãi tốt nhất và tổng quan tồn ghế (`flight_seats`).<br>4. Hệ thống hiển thị chi tiết chuyến bay. |
| **Alternative Flow** | `4a.` Actor chuyển sang tab xem **Sơ đồ ghế chuyến bay (`INV-02`)** hoặc **Cấu hình giá chuyến bay (`FFR-02`)**. |
| **Exceptional Flow** | `3a.` Chuyến bay không tồn tại, đã bị xóa mềm, hoặc khách gọi API public cho chuyến bay đang `CLOSED` → Hệ thống trả lỗi `1004 (RESOURCE_NOT_FOUND)`. |
| **Priority** | 1 (Critical) |

---

#### `FLT-03` — Create Flight (Tạo chuyến bay mới)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-03` |
| **UC Name** | Create Flight |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` tạo chuyến bay mới (bao gồm cả trường hợp tạo chuyến bay bổ sung tham chiếu tới chuyến bay gốc qua `parent_flight_id`). |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor đã đăng nhập và có quyền `FLIGHT_CREATE`.<br>2. Hãng bay (`airline_id`), Sân bay đi (`departure_airport_id`), Sân bay đến (`arrival_airport_id`) và Tàu bay (`aircraft_id`) đều tồn tại và đang `is_active = true`.<br>3. Tàu bay được chọn **đã được cấu hình sơ đồ ghế (`aircraft_seats`) đủ số lượng `seat_capacity`**. |
| **Post-condition** | 1. Chuyến bay mới được tạo với trạng thái mặc định `operation_status = DRAFT` và `sales_status = CLOSED`. |
| **Basic Flow** | 1. Actor chọn chức năng **Tạo chuyến bay mới**.<br>2. Hệ thống hiển thị biểu mẫu nhập thông tin chuyến bay.<br>3. Actor nhập Số hiệu chuyến bay (`flight_number`), chọn Hãng bay, Tàu bay, Sân bay đi, Sân bay đến, Giờ khởi hành dự kiến (`scheduled_departure`), Giờ đến dự kiến (`scheduled_arrival`) và Chuyến bay gốc (`parent_flight_id`, nếu là chuyến tăng cường/bổ sung).<br>4. Hệ thống kiểm tra các quy tắc nghiệp vụ:<br>   - Sân bay đi khác Sân bay đến (`departure_airport_id != arrival_airport_id`).<br>   - Giờ đến sau Giờ khởi hành (`scheduled_arrival > scheduled_departure`).<br>   - Không trùng cặp `(flight_number, scheduled_departure)` với chuyến bay chưa xóa mềm khác.<br>   - Tàu bay đã có đủ số dòng trong `aircraft_seats` bằng đúng `seat_capacity`.<br>5. Hệ thống lưu chuyến bay với `operation_status = DRAFT`, `sales_status = CLOSED`.<br>6. Hệ thống thông báo tạo chuyến bay thành công. |
| **Alternative Flow** | `3a.` Actor chọn tạo **Chuyến bay bổ sung** từ một chuyến bay gốc → Hệ thống gắn `parent_flight_id` trỏ tới chuyến bay gốc. |
| **Exceptional Flow** | `4a.` Sân bay đi trùng Sân bay đến hoặc Giờ đến ≤ Giờ khởi hành → Hệ thống từ chối và trả lỗi `1001`/`1006`.<br>`4b.` Tàu bay chưa cấu hình sơ đồ ghế hoặc tổng số ghế trong `aircraft_seats` chưa khớp `seat_capacity` → Hệ thống từ chối tạo chuyến bay và trả lỗi `1006`.<br>`4c.` Trùng cặp `(flight_number, scheduled_departure)` → Hệ thống trả lỗi `1005 (DUPLICATE_RESOURCE)`. |
| **Priority** | 1 (Critical) |

---

#### `FLT-04` — Update Flight (Cập nhật chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-04` |
| **UC Name** | Update Flight |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` cập nhật thông tin chuyến bay, lịch trình hoặc trạng thái vận hành trong phạm vi bảo toàn dữ liệu đặt chỗ hiện có. |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `FLIGHT_UPDATE`.<br>2. Chuyến bay tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Thông tin chuyến bay được cập nhật.<br>2. Nếu thay đổi giờ khởi hành/hạ cánh hoặc trạng thái trên chuyến bay đã có Booking, hệ thống tự động phát thông báo In-app (`FLIGHT_SCHEDULE_CHANGED`, `FLIGHT_DELAYED`, `FLIGHT_CANCELLED`) cho các khách hàng liên quan. |
| **Basic Flow** | 1. Actor chọn **Chỉnh sửa** trên một chuyến bay.<br>2. Hệ thống hiển thị thông tin hiện tại của chuyến bay.<br>3. Actor chỉnh sửa các trường thông tin được phép và gửi yêu cầu cập nhật.<br>4. Hệ thống kiểm tra xem chuyến bay đã phát sinh Booking hoặc tồn ghế đã giữ/đặt hay chưa:<br>   - Nếu đã có Booking, hệ thống cấm thay đổi `aircraft_id`, `airline_id`, `departure_airport_id`, `arrival_airport_id`.<br>   - Kiểm tra `scheduled_arrival > scheduled_departure` và không trùng `(flight_number, scheduled_departure)`.<br>5. Hệ thống lưu cập nhật, kích hoạt thông báo cho khách hàng (nếu có thay đổi lịch/trạng thái) và trả về kết quả. |
| **Alternative Flow** | `4a.` Chuyến bay chưa có bất kỳ Booking nào → Actor được phép đổi sang Tàu bay (`aircraft_id`) khác đã có đủ sơ đồ ghế. |
| **Exceptional Flow** | `4b.` Actor cố tình đổi Tàu bay hoặc Tuyến bay khi chuyến bay đã có Booking → Hệ thống từ chối và trả lỗi `1006`.<br>`4c.` Chuyến bay đã ở trạng thái kết thúc (`DEPARTED`, `ARRIVED`, `CANCELLED`) → Hệ thống chặn chỉnh sửa thông tin vận hành. |
| **Priority** | 2 (High) |

---

#### `FLT-05` — Transition Flight Status (Chuyển trạng thái vận hành chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-05` |
| **UC Name** | Transition Flight Status |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` chuyển trạng thái vận hành (`operation_status`) của chuyến bay theo đúng vòng đời hợp lệ (`DRAFT` → `SCHEDULED` → `BOARDING` / `DELAYED` → `DEPARTED` → `ARRIVED`, hoặc chuyển sang `CANCELLED`). |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `FLIGHT_UPDATE`.<br>2. Chuyến bay tồn tại và chưa ở trạng thái cuối (`ARRIVED`, `CANCELLED`). |
| **Post-condition** | 1. `operation_status` của chuyến bay được chuyển sang trạng thái mới.<br>2. Nếu chuyển sang `DEPARTED`, `ARRIVED` hoặc `CANCELLED`, hệ thống tự động đóng bán (`sales_status = CLOSED`).<br>3. Nếu chuyển sang `DELAYED` hoặc `CANCELLED`, hệ thống phát thông báo In-app cho toàn bộ khách hàng có Booking trên chuyến bay. |
| **Basic Flow** | 1. Actor mở chi tiết/cập nhật chuyến bay và chọn trạng thái vận hành mới.<br>2. Hệ thống kiểm tra quyền `FLIGHT_UPDATE` và kiểm tra tính hợp lệ của bước chuyển trạng thái.<br>3. Hệ thống cập nhật `operation_status` (và tự động chuyển `sales_status = CLOSED` nếu chuyến bay cất cánh hoặc bị hủy).<br>4. Hệ thống phát thông báo In-app cho khách hàng bị ảnh hưởng và thông báo thành công. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` Chuyển ngược vòng đời (ví dụ từ `DEPARTED` hoặc `ARRIVED` quay lại `SCHEDULED`/`DRAFT`) → Hệ thống từ chối và trả lỗi `1006`. |
| **Priority** | 2 (High) |

---

#### `FLT-06` — Open / Close Flight Sale (Mở bán / Đóng bán chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-06` |
| **UC Name** | Open / Close Flight Sale |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` kích hoạt mở bán (`POST /api/admin/flights/{id}/activate` → `sales_status = OPEN`) hoặc đóng bán (`POST /api/admin/flights/{id}/deactivate` → `sales_status = CLOSED`) cho chuyến bay. |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `FLIGHT_ACTIVATE` (khi mở bán) hoặc `FLIGHT_DEACTIVATE` (khi đóng bán).<br>2. Để mở bán (`OPEN`), chuyến bay phải có ít nhất 1 cấu hình giá `FlightFare` hợp lệ và đã được sinh tồn ghế `FlightSeat` đầy đủ. |
| **Post-condition** | 1. `sales_status` được cập nhật thành `OPEN` (và nếu `operation_status` đang là `DRAFT` thì chuyển sang `SCHEDULED`) hoặc `CLOSED`. |
| **Basic Flow** | 1. Actor chọn thao tác **Mở bán (`Activate`)** hoặc **Đóng bán (`Deactivate`)** trên một chuyến bay.<br>2. Hệ thống kiểm tra quyền hạn tương ứng.<br>3. Nếu là yêu cầu **Mở bán (`OPEN`)**, hệ thống kiểm tra:<br>   - Chuyến bay không ở trạng thái `DEPARTED`, `ARRIVED`, `CANCELLED`.<br>   - Chuyến bay đã có bảng giá `FlightFare` hợp lệ.<br>   - Chuyến bay đã có tồn ghế `FlightSeat` trong cơ sở dữ liệu.<br>4. Hệ thống cập nhật `sales_status` (`OPEN` hoặc `CLOSED`) và trả về thông tin chuyến bay. |
| **Alternative Flow** | `3a.` Khi chọn **Đóng bán (`CLOSED`)**, hệ thống đóng quyền tạo Booking mới ngay lập tức mà không ảnh hưởng tới các Booking đã tạo trước đó. |
| **Exceptional Flow** | `3b.` Yêu cầu Mở bán khi chuyến bay chưa cấu hình `FlightFare` hoặc chưa sinh `FlightSeat` Inventory → Hệ thống từ chối mở bán và trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`.<br>`3c.` Yêu cầu Mở bán khi chuyến bay đã `CANCELLED`, `DEPARTED` hoặc `ARRIVED` → Hệ thống từ chối mở bán. |
| **Priority** | 1 (Critical) |

---

#### `FLT-07` — Soft Delete Flight (Xóa mềm chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `FLT-07` |
| **UC Name** | Soft Delete Flight |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` xóa mềm một chuyến bay chưa phát sinh dữ liệu đặt vé. |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `FLIGHT_DEACTIVATE`.<br>2. Chuyến bay chưa có bất kỳ bản ghi `booking_segments` nào tham chiếu tới. |
| **Post-condition** | 1. Chuyến bay được đánh dấu `is_deleted = true`, `sales_status = CLOSED`, `deleted_at = now()`. |
| **Basic Flow** | 1. Actor chọn **Xóa** trên một chuyến bay và xác nhận.<br>2. Hệ thống kiểm tra quyền hạn và kiểm tra chuyến bay chưa phát sinh Booking.<br>3. Hệ thống cập nhật `is_deleted = true`, `sales_status = CLOSED`, `deleted_at = now()`.<br>4. Hệ thống thông báo xóa thành công. |
| **Alternative Flow** | `1a.` Actor hủy xác nhận xóa → Giữ nguyên chuyến bay. |
| **Exceptional Flow** | `2a.` Chuyến bay đã có Booking tham chiếu → Hệ thống từ chối xóa mềm và trả lỗi `1006`. |
| **Priority** | 2 (High) |

---

#### `SRCH-01` — Search One-way Flight & `SRCH-02` — Search Round-trip Flight (Tìm kiếm chuyến bay)

| Hạng mục | Nội dung đặc tả (`SRCH-01` & `SRCH-02`) |
| :--- | :--- |
| **UC ID** | `SRCH-01` (One-way), `SRCH-02` (Round-trip) |
| **UC Name** | Search One-way Flight / Search Round-trip Flight |
| **Description** | Cho phép khách hàng (`GUEST` / `CUSTOMER`) tìm kiếm các chuyến bay thẳng đang mở bán (`sales_status = OPEN`) theo Sân bay đi, Sân bay đến, Ngày đi (và Ngày về với Khứ hồi), số lượng hành khách (`ADULT`, `CHILD`, `INFANT`), kèm bảng giá trọn gói theo từng hạng vé và mức giảm khuyến mãi tự động tốt nhất. |
| **Actor** | GUEST / CUSTOMER |
| **Pre-condition** | 1. Sân bay đi khác Sân bay đến; tổng số ghế cần ngồi (`ADULT + CHILD`) nằm trong giới hạn cho phép (1–9 khách) và số `INFANT ≤ ADULT`. |
| **Post-condition** | 1. Danh sách chuyến bay thỏa mãn điều kiện tìm kiếm được trả về kèm danh sách hạng vé (`priced_fares`), số ghế trống và giá trọn gói cho từng đối tượng hành khách. |
| **Basic Flow** | 1. Người dùng chọn loại hành trình (**Một chiều** hoặc **Khứ hồi**), chọn Sân bay đi (`departure_airport_id`), Sân bay đến (`arrival_airport_id`), Ngày khởi hành (`departure_date`), Ngày về (nếu Khứ hồi) và số lượng hành khách.<br>2. Hệ thống kiểm tra tính hợp lệ của tham số tìm kiếm.<br>3. Hệ thống truy vấn các chuyến bay chưa xóa mềm có `sales_status = OPEN`, `operation_status` hợp lệ (`SCHEDULED`, `DELAYED`), khớp tuyến bay và ngày khởi hành, đồng thời còn số ghế `AVAILABLE` ≥ số ghế yêu cầu (`ADULT + CHILD`).<br>4. Với mỗi chuyến bay tìm được, hệ thống lấy bảng giá `FlightFare` đang trong thời hạn hiệu lực, tính giá `ADULT` (100%), `CHILD` (75%), `INFANT` (10%) và tính mức giảm tự động từ chương trình `Promotion` tốt nhất đủ điều kiện.<br>5. Với Khứ hồi (`SRCH-02`), hệ thống thực hiện tìm kiếm độc lập cho chiều đi (`Origin → Destination`) và chiều về (`Destination → Origin`).<br>6. Hệ thống hiển thị danh sách kết quả chuyến bay để người dùng so sánh và chọn hạng vé cho từng chặng. |
| **Alternative Flow** | `6a.` Người dùng lọc kết quả theo Hãng hàng không, Khung giờ cất cánh, Khoang ghế (`ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`) hoặc khoảng giá.<br>`6b.` Người dùng sắp xếp kết quả theo Giá tăng dần, Giờ khởi hành sớm nhất hoặc Thời gian bay ngắn nhất. |
| **Exceptional Flow** | `2a.` Sân bay đi trùng Sân bay đến, Ngày về nhỏ hơn Ngày đi hoặc số lượng hành khách không hợp lệ → Hệ thống trả lỗi `1001 (VALIDATION_ERROR)`.<br>`3a.` Không có chuyến bay nào thỏa điều kiện → Hệ thống trả về danh sách rỗng `[]` (trạng thái hợp lệ, mã `1000`). |
| **Priority** | 1 (Critical) |

---

### 3.2 Nhóm Quản lý Hạng vé, Quy định Hoàn vé & Gói Hành lý (`FCL-01..05`, `FRL-01..05`, `BAG-01..05`)

#### `FCL-01` đến `FCL-05` — Quản lý Hạng vé (Fare Class)

| Hạng mục | Nội dung đặc tả (`FCL-01` .. `FCL-05`) |
| :--- | :--- |
| **UC ID** | `FCL-01` (View List), `FCL-02` (View Detail), `FCL-03` (Create), `FCL-04` (Update & Toggle Active), `FCL-05` (Soft Delete) |
| **Description** | Quản lý danh mục hạng vé (`fare_classes`) của từng hãng hàng không, gắn với khoang ghế (`seat_class`: `ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`). |
| **Actor** | - Xem danh sách & chi tiết (`FCL-01`, `FCL-02`): STAFF / ADMIN (`FARE_CLASS_READ`, `FARE_CLASS_READ_DETAIL`)<br>- Tạo, Sửa, Xóa (`FCL-03..05`): ADMIN (`FARE_CLASS_CREATE`, `FARE_CLASS_UPDATE`, `FARE_CLASS_DELETE`) |
| **Pre-condition** | 1. Hãng hàng không (`airline_id`) liên kết phải tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Bản ghi `fare_classes` được tạo, cập nhật, bật/tắt `is_active` hoặc xóa mềm hợp lệ. |
| **Basic Flow** | 1. **Xem danh sách (`FCL-01`) & Chi tiết (`FCL-02`):** Truy vấn danh sách hạng vé, hỗ trợ lọc theo `airline_id`, `seat_class`, `is_active` và từ khóa.<br>2. **Tạo mới (`FCL-03`):** ADMIN chọn `airline_id`, nhập `fare_class_code` (duy nhất trong các bản ghi chưa xóa mềm, theo quy ước `<MÃ_HÃNG>_<MÃ_HẠNG>`), `fare_class_name` và `seat_class`. Hệ thống validate và lưu.<br>3. **Cập nhật (`FCL-04`):** ADMIN cập nhật thông tin hạng vé hoặc bật/tắt trạng thái `is_active` (đơn lẻ hoặc hàng loạt).<br>4. **Xóa mềm (`FCL-05`):** ADMIN yêu cầu xóa mềm hạng vé. Hệ thống kiểm tra hạng vé chưa phát sinh `flight_fares` hoặc `booking_segments`, sau đó đánh dấu `is_deleted = true`, `deleted_at = now()`. |
| **Alternative Flow** | `1a.` Tìm kiếm hạng vé theo mã hoặc tên hạng vé. |
| **Exceptional Flow** | `2a.` Trùng `fare_class_code` → Hệ thống trả lỗi `1005`.<br>`4a.` Hạng vé đã được sử dụng trong bảng giá chuyến bay hoặc đơn đặt vé → Hệ thống chặn xóa mềm và trả lỗi `1006`. |
| **Priority** | 2 (High) |

---

#### `FRL-01` đến `FRL-05` — Quản lý Quy định Hoàn vé theo Version (Fare Rule)

| Hạng mục | Nội dung đặc tả (`FRL-01` .. `FRL-05`) |
| :--- | :--- |
| **UC ID** | `FRL-01` (View List), `FRL-02` (View Detail), `FRL-03` (Create), `FRL-04` (Update & Toggle Active), `FRL-05` (Soft Delete) |
| **Description** | Quản lý quy định chính sách hoàn vé (`fare_rules`) cho từng hạng vé theo cơ chế đánh số phiên bản (`version` tự động tăng theo `fare_class_id`). Dữ liệu này dùng để hiển thị minh bạch chính sách hoàn vé cho khách hàng và chụp (`snapshot`) vào chặng đặt vé (`booking_segments.fare_rule_id`). |
| **Actor** | - Xem công khai quy định mới nhất (`FRL-01` qua `/api/public/fare-rules`): GUEST / CUSTOMER<br>- Xem quản trị (`FRL-01`, `FRL-02` qua `/api/admin/fare-rules`): STAFF / ADMIN (`FARE_RULE_READ`, `FARE_RULE_READ_DETAIL`)<br>- Tạo, Sửa, Xóa (`FRL-03..05`): ADMIN (`FARE_RULE_CREATE`, `FARE_RULE_UPDATE`, `FARE_RULE_DELETE`) |
| **Pre-condition** | 1. Hạng vé (`fare_class_id`) tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Phiên bản quy định hoàn vé được tạo mới với `version = max(version) + 1`, hoặc được cập nhật/xóa mềm đúng quy tắc bảo toàn lịch sử. |
| **Basic Flow** | 1. **Xem danh sách (`FRL-01`) & Chi tiết (`FRL-02`):** Khách hàng xem quy định hoàn vé hiệu lực mới nhất của từng hạng vé; Quản trị viên lọc theo `fare_class_id`, `is_active` và từ khóa.<br>2. **Tạo mới (`FRL-03`):** ADMIN chọn `fare_class_id`, nhập cờ cho phép hoàn (`is_refundable`), số giờ tối thiểu phải hủy trước giờ bay (`refund_min_hours_before_departure ≥ 0`), phần trăm hoàn (`refund_percent` từ `0` đến `100`), mô tả (`description`) và ngày bắt đầu hiệu lực (`effective_from`). Hệ thống tự động tính `version` tiếp theo cho `fare_class_id` và lưu bản ghi.<br>3. **Cập nhật (`FRL-04`):** ADMIN cập nhật thông tin quy định (nếu chưa bị snapshot vào Booking) hoặc bật/tắt `is_active`.<br>4. **Xóa mềm (`FRL-05`):** ADMIN xóa mềm quy định chưa bị tham chiếu bởi `booking_segments`. |
| **Alternative Flow** | `2a.` Khi `is_refundable = false`, hệ thống đặt `refund_percent = 0`. |
| **Exceptional Flow** | `3a.` Quy định đã được gắn vào `booking_segments` của khách hàng → Hệ thống chặn sửa các thông số làm sai lệch lịch sử hoặc chặn xóa mềm (`1006`), yêu cầu ADMIN tạo `version` mới. |
| **Priority** | 2 (High) |

---

#### `BAG-01` đến `BAG-05` — Quản lý Gói Hành lý Ký gửi (Baggage Option)

| Hạng mục | Nội dung đặc tả (`BAG-01` .. `BAG-05`) |
| :--- | :--- |
| **UC ID** | `BAG-01` (View List), `BAG-02` (View Detail), `BAG-03` (Create), `BAG-04` (Update & Toggle Active), `BAG-05` (Soft Delete) |
| **Description** | Quản lý danh mục gói hành lý ký gửi mua thêm (`baggage_options`) của từng hãng hàng không. |
| **Actor** | - Xem danh sách gói hành lý công khai (`BAG-01` qua `/api/public/baggage-options`): GUEST / CUSTOMER<br>- Xem quản trị (`BAG-01`, `BAG-02` qua `/api/admin/baggage-options`): STAFF / ADMIN (`BAGGAGE_READ`, `BAGGAGE_READ_DETAIL`)<br>- Tạo, Sửa, Xóa (`BAG-03..05`): ADMIN (`BAGGAGE_CREATE`, `BAGGAGE_UPDATE`, `BAGGAGE_DELETE`) |
| **Pre-condition** | 1. Hãng hàng không (`airline_id`) tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Gói hành lý được tạo, cập nhật hoặc xóa mềm hợp lệ. |
| **Basic Flow** | 1. **Xem danh sách (`BAG-01`) & Chi tiết (`BAG-02`):** Khách hàng lọc gói hành lý đang `ACTIVE` theo `airline_id`; Quản trị viên xem toàn bộ gói hành lý.<br>2. **Tạo mới (`BAG-03`) & Cập nhật (`BAG-04`):** ADMIN chọn `airline_id`, nhập tên gói (`name`), khối lượng (`weight_kg > 0`), đơn giá (`price ≥ 0`) và trạng thái `is_active`.<br>3. **Xóa mềm (`BAG-05`):** ADMIN xóa mềm gói hành lý chưa phát sinh trong `booking_baggages`. |
| **Alternative Flow** | `1a.` Lọc theo hãng hàng không (`airline_id`) và tìm kiếm theo tên gói. |
| **Exceptional Flow** | `2a.` `weight_kg ≤ 0` hoặc `price < 0` → Hệ thống trả lỗi `1001`.<br>`3a.` Gói hành lý đã được khách đặt mua trong `booking_baggages` → Hệ thống chặn xóa mềm (`1006`). |
| **Priority** | 2 (High) |

---

### 3.3 Nhóm Định giá Chuyến bay & Tồn ghế (`FFR-01..04`, `INV-01..03`)

#### `FFR-01` đến `FFR-04` — Quản lý Bảng giá theo Chuyến bay (Flight Fare)

| Hạng mục | Nội dung đặc tả (`FFR-01` .. `FFR-04`) |
| :--- | :--- |
| **UC ID** | `FFR-01` (Create/Configure), `FFR-02` (View List & Detail), `FFR-03` (Update), `FFR-04` (Delete) |
| **Description** | Thiết lập và quản lý bảng giá người lớn (`base_fare` + `tax_fee`) cho từng hạng vé (`fare_class_id`) trên một chuyến bay (`flight_id`) theo khoảng thời gian hiệu lực (`effective_from` – `effective_to`), đồng thời tự động suy diễn giá vé cho Trẻ em (75%) và Em bé (10%). |
| **Actor** | ADMIN / STAFF (`FLIGHT_FARE_READ`, `FLIGHT_FARE_READ_DETAIL`, `FLIGHT_FARE_CREATE`, `FLIGHT_FARE_UPDATE`, `FLIGHT_FARE_DELETE`) |
| **Pre-condition** | 1. Chuyến bay (`flight_id`) và Hạng vé (`fare_class_id`) đều tồn tại; Hạng vé phải thuộc cùng Hãng hàng không (`airline_id`) với Chuyến bay. |
| **Post-condition** | 1. Bản ghi `flight_fares` được lưu mà không xảy ra chồng lấn khoảng thời gian hiệu lực trên cùng cặp `(flight_id, fare_class_id)`. |
| **Basic Flow** | 1. **Xem danh sách & Chi tiết (`FFR-02`):** Actor xem các cấu hình giá theo `flight_id` và `fare_class_id`. Hệ thống trả về `base_fare`, `tax_fee`, tổng giá `ADULT` (`base_fare + tax_fee`), cùng giá suy diễn cho `CHILD` và `INFANT`.<br>2. **Tạo cấu hình giá (`FFR-01`):** Actor chọn `flight_id`, chọn `fare_class_id` (cùng hãng bay), nhập `base_fare ≥ 0`, `tax_fee ≥ 0`, `effective_from` và `effective_to` (có thể `null` nếu không giới hạn ngày kết thúc). Hệ thống kiểm tra không chồng lấn khoảng `[effective_from, effective_to)` với bản ghi hiện có của cùng `(flight_id, fare_class_id)` và lưu vào cơ sở dữ liệu.<br>3. **Cập nhật (`FFR-03`) & Xóa (`FFR-04`):** Actor chỉnh sửa giá/khoảng hiệu lực hoặc xóa dòng cấu hình giá chưa áp dụng. |
| **Alternative Flow** | `2a.` Thiết lập nhiều giai đoạn giá (ví dụ giá mở bán sớm và giá sát ngày bay) cho cùng một hạng vé trên một chuyến bay bằng các khoảng `[effective_from, effective_to)` nối tiếp nhau không giao nhau. |
| **Exceptional Flow** | `2b.` Khoảng thời gian `[effective_from, effective_to)` bị giao/chồng lấn với một cấu hình giá khác của cùng `(flight_id, fare_class_id)` → Hệ thống từ chối và trả lỗi `1005`/`1006`.<br>`2c.` `fare_class_id` không thuộc hãng hàng không khai thác chuyến bay hoặc `effective_to <= effective_from` → Hệ thống từ chối và trả lỗi `1006`. |
| **Priority** | 1 (Critical) |

---

#### `INV-01` — Generate / Save Flight Seat Inventory (Khởi tạo & Lưu tồn ghế chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `INV-01` |
| **UC Name** | Generate / Save Flight Seat Inventory |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` khởi tạo hoặc cập nhật danh sách tồn ghế (`flight_seats`) cho một chuyến bay dựa trên sơ đồ ghế mẫu (`aircraft_seats`) của tàu bay khai thác chuyến đó. |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `SEAT_INVENTORY_MANAGE`.<br>2. Chuyến bay tồn tại và tàu bay của chuyến đã có sơ đồ ghế `aircraft_seats` hợp lệ. |
| **Post-condition** | 1. Các bản ghi `flight_seats` của chuyến bay được khởi tạo/cập nhật đồng bộ với mã ghế (`seat_code`, ví dụ `1A`, `12C`), mức phụ thu (`seat_surcharge` lấy từ `seat_types.surcharge` hoặc cấu hình) và trạng thái ban đầu `AVAILABLE`. |
| **Basic Flow** | 1. Actor chọn một chuyến bay và kích hoạt **Khởi tạo / Lưu tồn ghế** (`PUT /api/admin/flights/{flightId}/seat-inventory`).<br>2. Hệ thống kiểm tra quyền `SEAT_INVENTORY_MANAGE` và kiểm tra sơ đồ ghế `aircraft_seats` của tàu bay.<br>3. Hệ thống đối chiếu danh sách ghế của tàu bay, sinh các bản ghi `flight_seats` tương ứng với trạng thái `AVAILABLE` (hoặc cập nhật phụ thu/trạng thái cho các ghế chưa bị `HOLD`/`BOOKED`).<br>4. Hệ thống trả về sơ đồ tồn ghế của chuyến bay và thông báo thành công. |
| **Alternative Flow** | `3a.` Tồn ghế đã được khởi tạo trước đó → Hệ thống cập nhật thông tin phụ thu hoặc trạng thái cho các ghế không bị khóa bởi giao dịch đặt vé. |
| **Exceptional Flow** | `2a.` Tàu bay chưa có sơ đồ ghế hợp lệ hoặc thao tác làm ảnh hưởng tới ghế đang ở trạng thái `HOLD` / `BOOKED` → Hệ thống từ chối và trả lỗi `1006`. |
| **Priority** | 1 (Critical) |

---

#### `INV-02` — View Flight Seat Map (Xem sơ đồ ghế chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `INV-02` |
| **UC Name** | View Flight Seat Map |
| **Description** | Cho phép khách hàng (`GUEST`/`CUSTOMER`) hoặc nhân viên quản trị (`STAFF`/`ADMIN`) xem sơ đồ ghế trực quan theo hàng/cột và trạng thái thực tế của từng ghế (`AVAILABLE`, `HOLD`, `BOOKED`, `BLOCKED`) trên một chuyến bay. |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Chuyến bay tồn tại và đã được khởi tạo tồn ghế `flight_seats`.<br>2. Với API quản trị (`/api/admin/flights/{flightId}/seat-map`): Actor có quyền `SEAT_INVENTORY_READ_DETAIL`. |
| **Post-condition** | 1. Sơ đồ ghế của chuyến bay kèm thông tin khoang, loại ghế, màu sắc, phụ thu và trạng thái từng ghế được hiển thị. |
| **Basic Flow** | 1. Actor mở sơ đồ ghế của một chuyến bay (`/api/public/flights/{id}/seat-map` hoặc `/api/admin/flights/{flightId}/seat-map`).<br>2. Hệ thống truy vấn danh sách `flight_seats` kết hợp với `aircraft_seats` và `seat_types`.<br>3. Hệ thống trả về cấu trúc sơ đồ ghế nhóm theo hàng, thông tin lối đi (`aisle_after`) và thống kê số lượng ghế theo từng trạng thái. |
| **Alternative Flow** | `3a.` Actor lọc hiển thị ghế theo khoang ghế (`seat_class`) hoặc trạng thái ghế. |
| **Exceptional Flow** | `2a.` Chuyến bay không tồn tại hoặc chưa mở bán (khi gọi từ vùng public) → Hệ thống trả lỗi `1004`. |
| **Priority** | 1 (Critical) |

---

#### `INV-03` — Block / Unblock Flight Seat (Khóa / Mở khóa ghế trên chuyến bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `INV-03` |
| **UC Name** | Block / Unblock Flight Seat |
| **Description** | Cho phép `ADMIN` hoặc `STAFF` khóa tạm thời một ghế vật lý trên chuyến bay (`AVAILABLE` → `BLOCKED`) vì lý do kỹ thuật/vận hành, hoặc mở khóa ghế trở lại (`BLOCKED` → `AVAILABLE`). |
| **Actor** | ADMIN / STAFF |
| **Pre-condition** | 1. Actor có quyền `SEAT_INVENTORY_MANAGE`.<br>2. Ghế chuyến bay (`flight_seat_id`) tồn tại và đang ở trạng thái `AVAILABLE` (khi khóa) hoặc `BLOCKED` (khi mở khóa). |
| **Post-condition** | 1. Trạng thái của `flight_seats` được chuyển đổi nguyên tử giữa `AVAILABLE` và `BLOCKED`, tăng chỉ số `@Version`. |
| **Basic Flow** | 1. Actor chọn một ghế trên sơ đồ ghế chuyến bay trong màn quản trị.<br>2. Actor chọn thao tác **Khóa ghế (`POST /api/admin/flight-seats/{id}/block`)** hoặc **Mở khóa ghế (`POST /api/admin/flight-seats/{id}/unblock`)**.<br>3. Hệ thống kiểm tra quyền `SEAT_INVENTORY_MANAGE` và kiểm tra trạng thái hiện tại của ghế.<br>4. Hệ thống cập nhật trạng thái ghế sang `BLOCKED` (hoặc `AVAILABLE`) và thông báo thành công. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `3a.` Ghế đang ở trạng thái `HOLD` (khách đang giữ chờ thanh toán) hoặc `BOOKED` (đã xuất vé) → Hệ thống **từ chối khóa/mở khóa** và trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`.<br>`3b.` Ghế không tồn tại → Hệ thống trả lỗi `1004`. |
| **Priority** | 2 (High) |

---

## 4. Tổng hợp Quy tắc Nghiệp vụ Phase 2 (Business Rules)

| Mã quy tắc | Nội dung quy tắc |
| :--- | :--- |
| `BR-FLIGHT-01` | Chuyến bay mới khởi tạo bắt buộc ở trạng thái `operation_status = DRAFT` và `sales_status = CLOSED`. Tàu bay được gán phải có đủ số ghế trong `aircraft_seats` bằng `seat_capacity`. |
| `BR-FLIGHT-02` | `operation_status` và `sales_status` độc lập nhau, nhưng chuyến bay chỉ được chuyển sang `sales_status = OPEN` khi đã có ít nhất 1 `FlightFare` hợp lệ và đã khởi tạo `FlightSeat` Inventory, đồng thời chưa ở trạng thái `DEPARTED`, `ARRIVED` hoặc `CANCELLED`. |
| `BR-FLIGHT-03` | Chuyến bay đã phát sinh Booking không được phép thay đổi tàu bay (`aircraft_id`), hãng bay (`airline_id`), sân bay đi/đến và không được phép xóa mềm. |
| `BR-FARE-01` | Bảng `flight_fares` chỉ lưu giá gốc của người lớn (`base_fare` + `tax_fee`). Giá trẻ em (`CHILD`) bằng 75% và giá em bé (`INFANT`) bằng 10% giá người lớn theo cấu hình hệ thống. |
| `BR-FARE-02` | Không cho phép hai bản ghi `flight_fares` của cùng cặp `(flight_id, fare_class_id)` có khoảng thời gian hiệu lực `[effective_from, effective_to)` chồng lấn nhau (kiểm soát bằng ràng buộc `EXCLUDE USING gist`). |
| `BR-FARE-03` | Quy định hoàn vé (`fare_rules`) được quản lý theo `version` tự động tăng trên từng `fare_class_id` để đảm bảo tính bất biến của dữ liệu quy định đã chụp vào các Booking lịch sử. |
| `BR-INV-01` | Quản trị viên chỉ được phép `Block`/`Unblock` các ghế đang ở trạng thái `AVAILABLE` hoặc `BLOCKED`; tuyệt đối không can thiệp vào ghế đang `HOLD` hoặc `BOOKED`. |
