# ĐẶC TẢ USE CASE — PHASE 3: ĐẶT VÉ, GIỮ GHẾ, THANH TOÁN, VÉ ĐIỆN TỬ & THỐNG KÊ (BOOKING CORE)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phiên bản:** v2.2 (Bản chuẩn hóa thiết kế hệ thống)  
**Phạm vi Phase 3:** Booking Lifecycle (One-way & Round-trip, Price Snapshot 4 bước, Public Lookup, Cancel Booking), Passenger Management, Seat Selection & 15-Minute Seat Hold (3-Layer Anti-Duplication), Baggage Selection, Voucher Application, Payment Processing (VNPay, payOS VietQR, Mock Gateway & Retry), E-Ticket Issuance & QR Verification, In-App & Email Notification, Operational & Overview Dashboard.

---

## 1. Mô hình Nghiệp vụ Cốt lõi Phase 3

### 1.1 Quy trình Đặt vé & Tính giá 4 Bước (Price Snapshot)
Khi khách hàng (`CUSTOMER`) tạo và hoàn thiện đơn đặt vé (`bookings`), hệ thống chụp lại toàn bộ thông tin giá tại thời điểm đặt vào `bookings`, `booking_segments`, `seat_holds` và `booking_baggages` theo công thức 4 bước bất biến:
1. **Bước 1 — Giá dòng vé cơ bản (`fare_amount`):** Một dòng vé = 1 hành khách trên 1 chặng bay (`booking_segments`). Giá dòng vé lấy từ `FlightFare` đang hiệu lực tại thời điểm đặt theo tỷ lệ `ADULT = 100%`, `CHILD = 75%`, `INFANT = 10%` của `(base_fare + tax_fee)`.
2. **Bước 2 — Giảm giá Khuyến mãi tự động (`promotion_discount_amount`):** Hệ thống tự động chọn chương trình `Promotion` đang hoạt động có mức giảm lớn nhất đủ điều kiện cho từng dòng vé `ADULT`/`CHILD` (không giảm cho `INFANT`).
3. **Bước 3 — Giảm giá Voucher từ Ví (`voucher_discount_amount`):** Khách hàng chọn 1 `UserVoucher` đang `AVAILABLE` từ ví cá nhân để áp vào toàn bộ đơn đặt vé (nếu thỏa `min_order_amount`, loại hành trình, phạm vi và không thuộc chuyến loại trừ). Voucher chuyển sang trạng thái `RESERVED`.
4. **Bước 4 — Cộng Phụ thu Chọn ghế & Hành lý mua thêm (`total_amount`):**
   $$\text{total\_amount} = \text{fare\_amount} - \text{promotion\_discount\_amount} - \text{voucher\_discount\_amount} + \text{seat\_surcharge\_amount} + \text{baggage\_amount}$$

### 1.2 Cơ chế Giữ ghế Tạm thời 15 Phút & Chống Đặt trùng 3 Lớp
- Đơn đặt vé mới tạo bắt đầu ở trạng thái `PENDING_PAYMENT` với hạn thanh toán `payment_expires_at = created_at + 15 phút`.
- Khi khách chọn ghế (`HOLD-01`), hệ thống bảo vệ chống tranh chấp đồng thời (High Concurrency) qua **3 lớp**:
  1. **Lớp 1 — Khóa phân tán Redis (Distributed Lock):** Khóa theo khóa `lock:flight_seat:{flightSeatId}` với cơ chế `SET NX EX`.
  2. **Lớp 2 — Cập nhật SQL nguyên tử có điều kiện kèm Khóa lạc quan (`@Version`):** Chỉ chuyển `flight_seats.status` từ `AVAILABLE` sang `HOLD` khi trạng thái hiện tại đang là `AVAILABLE`.
  3. **Lớp 3 — Partial Unique Index tại CSDL:** Ràng buộc duy nhất trên `seat_holds(flight_seat_id) WHERE status IN ('HOLD', 'CONFIRMED')`.
- Tiến trình nền (Scheduled Job) quét mỗi 60 giây để tự động chuyển các Booking/SeatHold quá hạn 15 phút sang `EXPIRED` / `RELEASED`, trả ghế về `AVAILABLE` và trả `UserVoucher` về `AVAILABLE`.

---

## 2. Vai trò của các Tác nhân (Actors) trong Phase 3

| Tác nhân (Actor) | Loại | Quyền hạn & Trách nhiệm trong Phase 3 |
| :--- | :--- | :--- |
| **GUEST** | End User | Tra cứu đặt chỗ công khai bằng Mã đặt chỗ (`booking_code`) + Email; xác thực vé điện tử qua mã QR. Không được tạo Booking. |
| **CUSTOMER** | End User | Tạo Booking (Một chiều/Khứ hồi), nhập Hành khách, chọn & giữ Ghế, chọn Hành lý, áp Voucher từ ví, Thanh toán & Thử lại thanh toán, Xem/Hủy Booking của chính mình, Xem Vé điện tử (`E-Ticket`) và Nhận/Đọc Thông báo. |
| **STAFF** | Internal User | Xem danh sách & chi tiết Booking toàn hệ thống để hỗ trợ vận hành; xem Dashboard vận hành (`Operational Dashboard`); nhận thông báo hệ thống. Không gán ghế thay khách và không thanh toán thay khách. |
| **ADMIN** | Internal User | Xem danh sách/chi tiết Booking & Giao dịch thanh toán toàn hệ thống; hủy Booking từ màn quản trị; xem cả Dashboard vận hành và Dashboard tổng quan doanh thu (`Overview Dashboard`). |
| **PAYMENT GATEWAY** | External Actor | Cổng thanh toán bên ngoài (VNPay Sandbox, payOS VietQR, Mock Gateway) xử lý giao dịch và gửi Callback / IPN / Webhook xác nhận kết quả thanh toán. |
| **SYSTEM** | Internal Actor | Tự động thu hồi ghế/đơn quá hạn 15 phút, tự động phát hành vé điện tử khi thanh toán thành công, phát thông báo In-app & Email và dọn dẹp thông báo quá 90 ngày. |

---

## 3. Danh mục Use Case (Use Case Catalogue — Phase 3)

| STT | Mã UC | Tên Use Case | Tác nhân (Actor) | Mô tả tóm tắt |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `BK-01` | Select Trip Type & Flights | CUSTOMER | Chọn loại hành trình (`ONE_WAY`/`ROUND_TRIP`), chuyến bay và hạng vé cho từng chặng. |
| 2 | `BK-02` | Create Booking | CUSTOMER | Tạo đơn đặt vé ở trạng thái `PENDING_PAYMENT` kèm Price Snapshot và hạn 15 phút. |
| 3 | `BK-03` | View Booking List | CUSTOMER / STAFF / ADMIN | Xem danh sách đơn đặt vé (cá nhân hoặc toàn hệ thống theo quyền). |
| 4 | `BK-04` | View Booking Detail | CUSTOMER / STAFF / ADMIN | Xem chi tiết đơn đặt vé, chặng bay, hành khách, ghế, hành lý và bảng giá. |
| 5 | `BK-05` | Cancel Booking | CUSTOMER / ADMIN | Hủy đơn đặt vé, giải phóng ghế/voucher đang giữ (không bao gồm tự hoàn tiền). |
| 6 | `BK-06` | Public Booking Lookup | GUEST / CUSTOMER | Tra cứu thông tin đặt chỗ công khai bằng Mã đặt chỗ (`booking_code`) và Email. |
| 7 | `BK-07` | Select Booking Baggage | CUSTOMER | Chọn và cập nhật gói hành lý ký gửi mua thêm cho hành khách trong Booking. |
| 8 | `BK-08` | Apply / Remove Voucher | CUSTOMER | Áp dụng hoặc gỡ Voucher từ ví cá nhân vào đơn đặt vé đang chờ thanh toán. |
| 9 | `PSG-01` | Enter Passenger Information | CUSTOMER | Nhập và kiểm tra danh sách hành khách (`ADULT`, `CHILD`, `INFANT`) cho Booking. |
| 10 | `PSG-02` | View Passenger Information | CUSTOMER / STAFF / ADMIN | Xem thông tin hành khách thuộc đơn đặt vé. |
| 11 | `PSG-03` | Update Passenger Information | CUSTOMER | Cập nhật danh sách hành khách khi đơn đặt vé đang ở trạng thái chờ thanh toán. |
| 12 | `HOLD-01` | Select & Hold Seat | CUSTOMER | Chọn ghế trên sơ đồ chuyến bay và giữ ghế tạm thời 15 phút (chống trùng 3 lớp). |
| 13 | `HOLD-02` | Release Seat Hold | CUSTOMER / SYSTEM | Nhả ghế đang giữ tạm thời khi khách đổi/bỏ ghế hoặc tự động nhả khi hết hạn 15 phút. |
| 14 | `PAY-01` | Create & Confirm Payment | CUSTOMER / PAYMENT GATEWAY | Khởi tạo giao dịch thanh toán (VNPay, payOS, VietQR) và xử lý Callback/Webhook. |
| 15 | `PAY-02` | Retry Payment | CUSTOMER / PAYMENT GATEWAY | Thực hiện thanh toán lại cho đơn `PENDING_PAYMENT` còn thời hạn khi lần trước thất bại. |
| 16 | `PAY-03` | View Payment Detail | CUSTOMER / STAFF / ADMIN | Xem chi tiết giao dịch thanh toán theo phạm vi quyền. |
| 17 | `TKT-01` | Issue & View E-Ticket | CUSTOMER / STAFF / ADMIN / SYSTEM | Tự động phát hành vé điện tử chuẩn IATA sau khi thanh toán thành công và xem vé. |
| 18 | `TKT-02` | Verify E-Ticket via QR Code | GUEST / CUSTOMER / STAFF / ADMIN | Xác thực tính hợp lệ của vé điện tử qua mã vé / QR Code công khai (ẩn PII nhạy cảm). |
| 19 | `NOTI-01` | Generate & Send Notification | SYSTEM | Phát thông báo In-app và gửi Email xác nhận cho 9 sự kiện nghiệp vụ (kèm `dedupe_key`). |
| 20 | `NOTI-02` | View & Mark Notifications Read | CUSTOMER / STAFF / ADMIN | Xem danh sách thông báo, đếm thông báo chưa đọc (Polling 60s) và đánh dấu đã đọc. |
| 21 | `DASH-01` | View Operational Dashboard | STAFF / ADMIN | Xem bảng điều khiển vận hành (chuyến bay sắp cất cánh, trạng thái chuyến, ghế trống). |
| 22 | `DASH-02` | View Overview & Revenue Dashboard | ADMIN | Xem bảng điều khiển tổng quan quản trị, thống kê số lượng Booking và biểu đồ doanh thu. |

---

## 4. Đặc tả Chi tiết Use Case (Use Case Specifications)

### 4.1 Nhóm Đặt vé, Hành khách, Giữ ghế, Hành lý & Voucher (`BK-01..08`, `PSG-01..03`, `HOLD-01..02`)

#### `BK-01` — Select Trip Type & Flights (Chọn hành trình, chuyến bay & hạng vé)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-01` |
| **UC Name** | Select Trip Type & Flights |
| **Description** | Cho phép `CUSTOMER` chọn loại hành trình (`ONE_WAY` hoặc `ROUND_TRIP`) và chọn chuyến bay kèm hạng vé (`FareClass`) riêng biệt cho từng chặng bay trước khi khởi tạo đơn đặt vé. |
| **Actor** | CUSTOMER |
| **Pre-condition** | 1. Khách hàng đã thực hiện tìm kiếm chuyến bay (`SRCH-01` hoặc `SRCH-02`). |
| **Post-condition** | 1. Thông tin loại hành trình, chuyến bay chiều đi (và chiều về nếu là `ROUND_TRIP`) cùng hạng vé của từng chặng được xác định hợp lệ. |
| **Basic Flow** | 1. CUSTOMER chọn loại hành trình `ONE_WAY` (1 chặng) hoặc `ROUND_TRIP` (2 chặng).<br>2. CUSTOMER chọn chuyến bay và hạng vé (`fare_class_id`) cho chặng đi (`segment_order = 1`).<br>3. Nếu là `ROUND_TRIP`, CUSTOMER chọn tiếp chuyến bay và hạng vé cho chặng về (`segment_order = 2`, có giờ khởi hành sau giờ đến của chặng đi).<br>4. Hệ thống ghi nhận lựa chọn chặng bay, hạng vé và quy định hoàn vé (`FareRule`) đang hiệu lực của từng chặng để chuyển sang bước nhập hành khách. |
| **Alternative Flow** | `2a.` CUSTOMER thay đổi hạng vé hoặc đổi sang chuyến bay khác trước khi xác nhận tạo đơn → Hệ thống cập nhật lại bảng tính giá dự kiến. |
| **Exceptional Flow** | `3a.` Với hành trình `ROUND_TRIP`, chuyến bay chiều về có giờ khởi hành trước giờ hạ cánh của chuyến bay chiều đi hoặc trùng chuyến bay → Hệ thống từ chối và yêu cầu chọn lại. |
| **Priority** | 1 (Critical) |

---

#### `BK-02` — Create Booking (Khởi tạo đơn đặt vé)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-02` |
| **UC Name** | Create Booking |
| **Description** | Cho phép `CUSTOMER` đã đăng nhập tạo đơn đặt vé (`POST /api/bookings`) với trạng thái khởi tạo `PENDING_PAYMENT`, chụp lại bảng giá (`Price Snapshot`) và bắt đầu thời hạn giữ chỗ/thanh toán 15 phút. |
| **Actor** | CUSTOMER |
| **Pre-condition** | 1. CUSTOMER đã đăng nhập và có quyền `BOOKING_CREATE`.<br>2. Các chuyến bay được chọn đang mở bán (`sales_status = OPEN`), còn đủ số ghế trống cho hành khách (`ADULT + CHILD`) và có cấu hình giá `FlightFare` hợp lệ. |
| **Post-condition** | 1. Bản ghi `bookings` được tạo với mã `booking_code` (PNR) và `order_code` duy nhất, `status = PENDING_PAYMENT`, `payment_expires_at = now() + 15 phút`.<br>2. Các bản ghi `booking_segments` (chụp `fare_rule_id`, `fare_amount_at_booking`, `promotion_id`, `promotion_discount_amount`) và `passengers` (kèm `seat_holds`, `booking_baggages`, `user_vouchers` nếu gửi kèm ngay lúc tạo) được lưu trong cùng một Transaction. |
| **Basic Flow** | 1. CUSTOMER hoàn tất thông tin chặng bay, hạng vé, danh sách hành khách (và tùy chọn ghế ngồi, hành lý, voucher) rồi gửi yêu cầu **Tạo đơn đặt vé** (`POST /api/bookings`).<br>2. Hệ thống kiểm tra quyền `BOOKING_CREATE` và kiểm tra điều kiện số lượng hành khách (tổng 1–9 khách, có ít nhất 1 `ADULT`, số `INFANT ≤ ADULT`).<br>3. Hệ thống kiểm tra trạng thái mở bán của từng chuyến bay, lấy `FlightFare` và phiên bản `FareRule` đang hiệu lực mới nhất của từng chặng.<br>4. Hệ thống thực hiện tính giá 4 bước: tính giá dòng vé (`ADULT`, `CHILD`, `INFANT`), áp `Promotion` tự động tốt nhất cho từng chặng, kiểm tra & giữ `UserVoucher` (nếu có), tính phụ thu ghế và hành lý.<br>5. Hệ thống sinh mã `booking_code` (PNR 6–8 ký tự) và `order_code`, lưu `bookings`, `booking_segments`, `passengers` (cùng `seat_holds`, `booking_baggages` nếu có) với hạn thanh toán 15 phút.<br>6. Hệ thống trả về thông tin chi tiết đơn đặt vé (`BookingDetailResponse`) và chuyển khách sang bước Thanh toán. |
| **Alternative Flow** | `1a.` CUSTOMER tạo đơn đặt vé với thông tin chặng bay và hành khách trước, sau đó gọi các bước bổ sung ghế (`HOLD-01`), hành lý (`BK-07`) hoặc áp voucher (`BK-08`) trước khi thanh toán. |
| **Exceptional Flow** | `2a.` Tổng số hành khách > 9, hoặc không có `ADULT`, hoặc số `INFANT > ADULT` → Hệ thống từ chối tạo đơn và trả lỗi `1006`.<br>`3a.` Chuyến bay đã đóng bán (`CLOSED`), không đủ ghế trống hoặc không có `FlightFare` hiệu lực → Hệ thống từ chối và trả lỗi `1006`. |
| **Priority** | 1 (Critical) |

---

#### `BK-03` — View Booking List & `BK-04` — View Booking Detail (Xem danh sách & Chi tiết đơn đặt vé)

| Hạng mục | Nội dung đặc tả (`BK-03` & `BK-04`) |
| :--- | :--- |
| **UC ID** | `BK-03` (View List), `BK-04` (View Detail) |
| **UC Name** | View Booking List / View Booking Detail |
| **Description** | Cho phép `CUSTOMER` xem danh sách và chi tiết các đơn đặt vé của chính mình (`/api/bookings`, `/api/bookings/{id}`), hoặc cho phép `STAFF`/`ADMIN` xem danh sách và chi tiết toàn bộ đơn đặt vé trong hệ thống (`/api/admin/bookings`, `/api/admin/bookings/{id}`). |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Actor đã đăng nhập: CUSTOMER cần quyền `BOOKING_READ_SELF`; STAFF/ADMIN cần quyền `BOOKING_READ`. |
| **Post-condition** | 1. Danh sách hoặc chi tiết đơn đặt vé (gồm chặng bay, hành khách, ghế giữ, hành lý, voucher, bảng giá, giao dịch thanh toán và vé điện tử) được hiển thị đúng phạm vi phân quyền. |
| **Basic Flow** | 1. Actor mở trang **Đặt chỗ của tôi** (CUSTOMER) hoặc **Quản lý đặt chỗ** (STAFF/ADMIN).<br>2. Hệ thống kiểm tra quyền truy cập và lọc dữ liệu theo `user_id` của chính khách hàng (nếu ở vùng self-service) hoặc toàn hệ thống (nếu ở vùng quản trị).<br>3. Khi Actor chọn một đơn đặt vé (`BK-04`), hệ thống kiểm tra quyền sở hữu (`booking.user_id == currentUserId` đối với CUSTOMER), nạp đầy đủ thông tin chi tiết đơn và hiển thị. |
| **Alternative Flow** | `2a.` Lọc danh sách đơn đặt vé theo trạng thái (`PENDING_PAYMENT`, `CONFIRMED`, `CANCELLED`, `EXPIRED`), tìm kiếm theo mã đặt chỗ (`booking_code`), phân trang. |
| **Exceptional Flow** | `3a.` CUSTOMER cố tình xem đơn đặt vé thuộc về người dùng khác (vi phạm IDOR) → Hệ thống từ chối truy cập và trả lỗi `1003`/`1004`.<br>`3b.` Đơn đặt vé không tồn tại → Trả lỗi `1004`. |
| **Priority** | 1 (Critical) |

---

#### `BK-05` — Cancel Booking (Hủy đơn đặt vé)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-05` |
| **UC Name** | Cancel Booking |
| **Description** | Cho phép `CUSTOMER` hủy đơn đặt vé của chính mình (`POST /api/bookings/{id}/cancel`) hoặc `ADMIN` hủy đơn đặt vé từ màn quản trị (`POST /api/admin/bookings/{id}/cancel`), đồng thời giải phóng toàn bộ tài nguyên ghế, voucher và vé điện tử liên quan. Hệ thống không tự động hoàn tiền trực tuyến; khách hàng liên hệ đại lý theo chính sách hoàn vé đã chụp (`FareRule`). |
| **Actor** | CUSTOMER / ADMIN |
| **Pre-condition** | 1. CUSTOMER có quyền `BOOKING_CANCEL_SELF` (chỉ hủy đơn của chính mình) hoặc ADMIN có quyền `BOOKING_READ`/`BOOKING_CANCEL`.<br>2. Đơn đặt vé đang ở trạng thái cho phép hủy (`PENDING_PAYMENT` hoặc `CONFIRMED` trước giờ khởi hành theo quy định). |
| **Post-condition** | 1. Đơn đặt vé chuyển sang `status = CANCELLED`, ghi nhận `cancelled_at = now()` và `cancel_reason`.<br>2. Các bản ghi `seat_holds` chuyển sang `RELEASED` và ghế `flight_seats` được trả về `AVAILABLE`.<br>3. Nếu đơn đang giữ `UserVoucher` ở trạng thái `RESERVED`, voucher được trả về `AVAILABLE` (xóa liên kết `booking_id`).<br>4. Nếu đơn đã phát hành `e_tickets`, toàn bộ vé điện tử chuyển sang `status = CANCELLED`.<br>5. Hệ thống phát thông báo In-app (`BOOKING_CANCELLED`) cho khách hàng. |
| **Basic Flow** | 1. Actor mở chi tiết đơn đặt vé và chọn **Hủy đặt vé**.<br>2. Hệ thống hiển thị hộp thoại xác nhận hủy và cho phép nhập lý do hủy (`cancel_reason`).<br>3. Actor xác nhận hủy.<br>4. Hệ thống kiểm tra quyền sở hữu/quyền quản trị và kiểm tra trạng thái hiện tại của đơn đặt vé.<br>5. Hệ thống cập nhật `booking.status = CANCELLED`, giải phóng ghế (`seat_holds` → `RELEASED`, `flight_seats` → `AVAILABLE`), hoàn trả `UserVoucher` (nếu đơn chưa thanh toán), hủy các `ETicket` đã phát hành (nếu có) và phát thông báo `BOOKING_CANCELLED`.<br>6. Hệ thống trả về chi tiết đơn đã hủy và hiển thị thông báo thành công. |
| **Alternative Flow** | `3a.` Actor nhấn hủy bỏ tại hộp thoại xác nhận → Không thay đổi trạng thái đơn. |
| **Exceptional Flow** | `4a.` Đơn đặt vé đã ở trạng thái `CANCELLED` hoặc `EXPIRED`, hoặc chuyến bay đã khởi hành (`DEPARTED`/`ARRIVED`) → Hệ thống từ chối hủy và trả lỗi `1006`.<br>`4b.` CUSTOMER yêu cầu hủy đơn không thuộc sở hữu của mình → Hệ thống từ chối truy cập. |
| **Priority** | 1 (Critical) |

---

#### `BK-06` — Public Booking Lookup (Tra cứu đặt chỗ công khai)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-06` |
| **UC Name** | Public Booking Lookup |
| **Description** | Cho phép khách vãng lai (`GUEST`) hoặc khách hàng (`CUSTOMER`) tra cứu nhanh tình trạng và chi tiết đơn đặt chỗ trên trang công khai (`GET /api/public/bookings/lookup`) bằng cặp thông tin Mã đặt chỗ (`booking_code`) và địa chỉ Email. |
| **Actor** | GUEST / CUSTOMER |
| **Pre-condition** | 1. Người dùng có Mã đặt chỗ (`booking_code` / PNR) và Email của người đặt hoặc hành khách trong đơn. |
| **Post-condition** | 1. Thông tin chi tiết đơn đặt chỗ được hiển thị nếu cả Mã đặt chỗ và Email đều khớp. |
| **Basic Flow** | 1. Người dùng mở mục **Tra cứu đặt chỗ** trên trang công khai.<br>2. Người dùng nhập Mã đặt chỗ (`booking_code`) và Email (`email`), sau đó nhấn **Tra cứu**.<br>3. Hệ thống tìm đơn đặt vé theo `booking_code` và đối chiếu `email` (không phân biệt hoa thường) với email tài khoản đặt vé hoặc email của hành khách trong đơn.<br>4. Hệ thống trả về thông tin chi tiết đơn đặt chỗ, lịch bay và trạng thái vé. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` Thiếu `booking_code` hoặc `email` → Hệ thống trả lỗi `1001`.<br>`3a.` Mã đặt chỗ không tồn tại hoặc Email không khớp → Hệ thống trả lỗi `1004 (RESOURCE_NOT_FOUND)` để không tiết lộ sự tồn tại của mã đơn. |
| **Priority** | 2 (High) |

---

#### `BK-07` — Select Booking Baggage (Chọn gói hành lý cho Booking)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-07` |
| **UC Name** | Select Booking Baggage |
| **Description** | Cho phép `CUSTOMER` chọn hoặc cập nhật danh sách gói hành lý ký gửi mua thêm (`POST /api/bookings/{id}/baggages`) cho từng hành khách trong đơn đặt vé đang chờ thanh toán. |
| **Actor** | CUSTOMER |
| **Pre-condition** | 1. CUSTOMER đã đăng nhập, là chủ sở hữu của Booking và có quyền `BOOKING_CREATE`.<br>2. Booking đang ở trạng thái `PENDING_PAYMENT` và chưa hết hạn thanh toán. |
| **Post-condition** | 1. Các bản ghi `booking_baggages` được lưu kèm giá chụp tại thời điểm chọn (`unit_price_at_booking`).<br>2. Tổng tiền hành lý (`baggage_amount`) và tổng tiền thanh toán (`total_amount`) của Booking được tính toán lại chính xác. |
| **Basic Flow** | 1. CUSTOMER chọn gói hành lý (`baggage_option_id`) và số lượng (`quantity > 0`) cho từng hành khách (`passenger_id`) trong đơn đặt vé.<br>2. Hệ thống kiểm tra quyền sở hữu Booking, trạng thái `PENDING_PAYMENT`, sự tồn tại của hành khách trong Booking và gói hành lý đang `is_active = true`.<br>3. Hệ thống lưu danh sách `booking_baggages` với `unit_price_at_booking = baggageOption.price`.<br>4. Hệ thống tính lại `booking.baggage_amount` và `booking.total_amount`, sau đó trả về chi tiết Booking đã cập nhật. |
| **Alternative Flow** | `1a.` CUSTOMER gửi danh sách hành lý rỗng để bỏ toàn bộ gói hành lý mua thêm → Hệ thống đặt `baggage_amount = 0` và tính lại `total_amount`. |
| **Exceptional Flow** | `2a.` Booking không còn ở trạng thái `PENDING_PAYMENT` hoặc đã hết hạn → Hệ thống từ chối và trả lỗi `1006`.<br>`2b.` `passenger_id` không thuộc Booking hoặc `baggage_option_id` không hợp lệ → Hệ thống trả lỗi `1004`/`1006`. |
| **Priority** | 2 (High) |

---

#### `BK-08` — Apply / Remove Voucher (Áp dụng / Gỡ Voucher trong Booking)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `BK-08` |
| **UC Name** | Apply / Remove Voucher |
| **Description** | Cho phép `CUSTOMER` chọn một Voucher đang khả dụng trong ví cá nhân để áp vào đơn đặt vé (`POST /api/bookings/{id}/voucher`) hoặc gỡ Voucher đã áp khỏi đơn (`DELETE /api/bookings/{id}/voucher`). |
| **Actor** | CUSTOMER |
| **Pre-condition** | 1. CUSTOMER đã đăng nhập, là chủ sở hữu của Booking và có quyền `VOUCHER_APPLY`.<br>2. Booking đang ở trạng thái `PENDING_PAYMENT` và còn thời hạn thanh toán. |
| **Post-condition** | 1. Khi áp Voucher: Bản ghi `user_vouchers` chuyển sang `status = RESERVED`, gắn `booking_id` và `discount_amount`; `booking.voucher_discount_amount` và `booking.total_amount` được cập nhật.<br>2. Khi gỡ Voucher: Bản ghi `user_vouchers` trở về `status = AVAILABLE`, xóa `booking_id` và `discount_amount`; `booking.voucher_discount_amount` về `0`. |
| **Basic Flow** | 1. CUSTOMER mở danh sách Voucher trong ví của mình trên màn hình đặt vé và chọn một Voucher (`user_voucher_id`).<br>2. Hệ thống kiểm tra quyền sở hữu Booking và quyền sở hữu `UserVoucher`.<br>3. Hệ thống kiểm tra điều kiện áp dụng của Voucher:<br>   - `user_voucher.status == AVAILABLE` và chưa quá hạn `expires_at`.<br>   - Định nghĩa `Voucher` đang `is_active = true`, trong khoảng `start_date` .. `end_date`.<br>   - Loại hành trình của Booking khớp `applicable_trip_type` (`ANY`, `ONE_WAY`, `ROUND_TRIP`).<br>   - Tổng tiền vé hợp lệ (không tính `INFANT`) đạt mức tối thiểu `min_order_amount`.<br>   - Chuyến bay/hạng vé của Booking thỏa mãn `voucher_scopes` và không nằm trong `voucher_excluded_flights`.<br>4. Hệ thống tính số tiền giảm (áp trần `max_discount_amount` nếu là `PERCENT`), chuyển `user_voucher` sang `RESERVED` (nếu trước đó đơn đang giữ một voucher khác thì nhả voucher cũ về `AVAILABLE`), cập nhật `booking.voucher_discount_amount` và `booking.total_amount`.<br>5. Hệ thống trả về thông tin Booking đã cập nhật giá. |
| **Alternative Flow** | `1a.` CUSTOMER chọn **Gỡ Voucher** (`DELETE /api/bookings/{id}/voucher`) → Hệ thống trả `user_voucher` đang gắn với Booking về `AVAILABLE`, đặt `voucher_discount_amount = 0` và tính lại `total_amount`. |
| **Exceptional Flow** | `3a.` Voucher đã hết hạn, không đủ giá trị đơn tối thiểu `min_order_amount`, hoặc chuyến bay thuộc danh sách loại trừ → Hệ thống từ chối áp dụng và trả lỗi `1006` kèm thông báo lý do cụ thể. |
| **Priority** | 2 (High) |

---

#### `PSG-01` — Enter Passenger Information, `PSG-02` — View & `PSG-03` — Update Passenger Information

| Hạng mục | Nội dung đặc tả (`PSG-01`, `PSG-02`, `PSG-03`) |
| :--- | :--- |
| **UC ID** | `PSG-01` (Enter), `PSG-02` (View), `PSG-03` (Update) |
| **UC Name** | Enter / View / Update Passenger Information |
| **Description** | Quản lý thông tin hành khách (`passengers`: Họ tên, Giới tính `MALE`/`FEMALE`/`OTHER`, Ngày sinh `birth_date`, Loại hành khách `ADULT`/`CHILD`/`INFANT`, Số giấy tờ tùy thân `passport_number`, Điện thoại, Email) gắn với đơn đặt vé. |
| **Actor** | CUSTOMER (Xem: CUSTOMER / STAFF / ADMIN) |
| **Pre-condition** | 1. Với nhập mới/cập nhật (`PSG-01`, `PSG-03` qua `POST /api/bookings/{id}/passengers`): CUSTOMER có quyền `PASSENGER_CREATE`, là chủ sở hữu Booking và Booking đang ở trạng thái `PENDING_PAYMENT`. |
| **Post-condition** | 1. Danh sách hành khách hợp lệ được lưu gắn với Booking; tổng giá vé của Booking được tính lại theo đúng cơ cấu hành khách (`ADULT`, `CHILD`, `INFANT`). |
| **Basic Flow** | 1. **Nhập / Cập nhật hành khách (`PSG-01`, `PSG-03`):** CUSTOMER nhập thông tin cho từng hành khách trong đơn đặt vé.<br>2. Hệ thống kiểm tra tính hợp lệ của từng hành khách:<br>   - Tổng số hành khách từ 1 đến 9 người.<br>   - Có ít nhất 1 người lớn (`ADULT`).<br>   - Số lượng em bé (`INFANT`) không vượt quá số lượng người lớn (`INFANT ≤ ADULT`).<br>   - Độ tuổi tính theo `birth_date` phù hợp với phân loại `ADULT` (≥ 12 tuổi), `CHILD` (2 đến dưới 12 tuổi), `INFANT` (< 2 tuổi).<br>3. Hệ thống lưu danh sách hành khách, tính lại bảng giá Booking và trả về kết quả.<br>4. **Xem thông tin hành khách (`PSG-02`):** Hiển thị danh sách hành khách trong chi tiết Booking. |
| **Alternative Flow** | `1a.` CUSTOMER chọn tự động điền thông tin từ hồ sơ tài khoản đang đăng nhập cho hành khách người lớn đầu tiên. |
| **Exceptional Flow** | `2a.` Thiếu họ tên, ngày sinh không hợp lệ hoặc vi phạm tỷ lệ `INFANT > ADULT` / tổng khách > 9 → Hệ thống từ chối và trả lỗi `1001`/`1006`.<br>`1b.` Booking đã chuyển sang `CONFIRMED`, `CANCELLED` hoặc `EXPIRED` → Hệ thống chặn thay đổi danh sách hành khách (`1006`). |
| **Priority** | 1 (Critical) |

---

#### `HOLD-01` — Select & Hold Seat & `HOLD-02` — Release Seat Hold (Chọn, Giữ ghế 15 phút & Nhả ghế)

| Hạng mục | Nội dung đặc tả (`HOLD-01` & `HOLD-02`) |
| :--- | :--- |
| **UC ID** | `HOLD-01` (Select & Hold Seat), `HOLD-02` (Release Seat Hold) |
| **UC Name** | Select & Hold Seat / Release Seat Hold |
| **Description** | Cho phép `CUSTOMER` chọn ghế vật lý (`flight_seat_id`) cho từng hành khách (`ADULT` hoặc `CHILD`) trong đơn đặt vé (`POST /api/bookings/{id}/seats/hold`) với cơ chế khóa chống trùng 3 lớp trong 15 phút, hoặc nhả ghế đang giữ (`DELETE /api/bookings/{bookingId}/seats/hold/{seatHoldId}`). |
| **Actor** | CUSTOMER (Tự động nhả khi hết hạn: SYSTEM) |
| **Pre-condition** | 1. CUSTOMER đã đăng nhập, là chủ sở hữu Booking và có quyền `BOOKING_CREATE`.<br>2. Booking đang ở trạng thái `PENDING_PAYMENT` và chưa hết hạn.<br>3. Hành khách được chọn ghế là `ADULT` hoặc `CHILD` (hành khách `INFANT` ngồi cùng người lớn, không giữ ghế riêng).<br>4. Ghế `flight_seats` thuộc một chặng bay của Booking, khớp khoang ghế (`seat_class`) của hạng vé đã chọn và đang ở trạng thái `AVAILABLE`. |
| **Post-condition** | 1. Khi giữ ghế (`HOLD-01`): `flight_seats.status` chuyển sang `HOLD` (tăng `version`), bản ghi `seat_holds` được tạo với `status = HOLD`, chụp `surcharge_at_booking` và `hold_expires_at = booking.payment_expires_at`; tổng phụ thu ghế (`seat_surcharge_amount`) và `total_amount` của Booking được cập nhật.<br>2. Khi nhả ghế (`HOLD-02`): `seat_holds.status` chuyển sang `RELEASED`, `flight_seats.status` trở về `AVAILABLE`; tổng phụ thu ghế của Booking được trừ tương ứng. |
| **Basic Flow** | 1. **Giữ ghế (`HOLD-01`):** CUSTOMER chọn một hành khách (`passenger_id`) và chọn một ghế trống (`flight_seat_id`) trên sơ đồ ghế chuyến bay.<br>2. Hệ thống lấy khóa phân tán Redis `lock:flight_seat:{flightSeatId}` (Lớp 1).<br>3. Nếu hành khách này đang giữ một ghế khác trên cùng chuyến bay, hệ thống tự động nhả ghế cũ về `AVAILABLE`.<br>4. Hệ thống thực thi câu lệnh cập nhật nguyên tử chuyển `flight_seats` từ `AVAILABLE` sang `HOLD` (Lớp 2) và chèn bản ghi `seat_holds` với `status = HOLD` (Lớp 3 — Partial Unique Index).<br>5. Hệ thống cộng `surcharge_at_booking` vào `booking.seat_surcharge_amount`, cập nhật `booking.total_amount`, giải phóng khóa Redis và trả về thông tin giữ ghế (`HoldSeatResponse`).<br>6. **Nhả ghế (`HOLD-02`):** Khi CUSTOMER bỏ chọn ghế hoặc khi tiến trình nền quét thấy `hold_expires_at < now()`, hệ thống chuyển `seat_holds.status = RELEASED`, trả `flight_seats.status = AVAILABLE` và tính lại tổng tiền Booking. |
| **Alternative Flow** | `3a.` CUSTOMER đổi từ ghế A sang ghế B trên cùng chặng bay → Hệ thống nhả ghế A và giữ ghế B trong cùng một thao tác. |
| **Exceptional Flow** | `2a./4a.` Ghế vừa bị người dùng khác giữ hoặc đặt trước (không lấy được khóa Redis hoặc cập nhật SQL ảnh hưởng 0 dòng) → Hệ thống từ chối ngay lập tức và trả lỗi `1006` ("Ghế đã có người chọn, vui lòng chọn ghế khác").<br>`1a.` Chọn ghế riêng cho hành khách loại `INFANT` hoặc chọn ghế khác khoang với hạng vé → Hệ thống từ chối và trả lỗi `1006`. |
| **Priority** | 1 (Critical) |

---

### 4.2 Nhóm Thanh toán & Vé điện tử (`PAY-01..03`, `TKT-01..02`)

#### `PAY-01` — Create & Confirm Payment (Khởi tạo & Xác nhận Thanh toán)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `PAY-01` |
| **UC Name** | Create & Confirm Payment |
| **Description** | Cho phép `CUSTOMER` khởi tạo giao dịch thanh toán cho đơn đặt vé đang `PENDING_PAYMENT` (`POST /api/bookings/{id}/payments`) qua cổng thanh toán (VNPay Sandbox, payOS VietQR / Chuyển khoản ngân hàng, hoặc Mock Gateway) và xử lý kết quả Callback / IPN / Webhook bất đồng bộ có kiểm soát chống trùng (Idempotency). |
| **Actor** | CUSTOMER / PAYMENT GATEWAY |
| **Pre-condition** | 1. CUSTOMER có quyền `PAYMENT_CREATE` và là chủ sở hữu của Booking.<br>2. Booking đang ở trạng thái `PENDING_PAYMENT` và chưa quá hạn `payment_expires_at`. |
| **Post-condition** | 1. Bản ghi `payments` được khởi tạo ở trạng thái `PENDING` với số tiền `amount = booking.total_amount`.<br>2. Khi nhận kết quả thanh toán thành công (`SUCCESS`):<br>   - `payments.status` chuyển sang `SUCCESS`, lưu `gateway_transaction_id` và `paid_at`.<br>   - `bookings.status` chuyển sang `CONFIRMED`.<br>   - Toàn bộ `seat_holds` của Booking chuyển sang `CONFIRMED` và `flight_seats` chuyển sang `BOOKED`.<br>   - `UserVoucher` đang `RESERVED` (nếu có) chuyển sang `USED` kèm `used_at = now()`.<br>   - Hệ thống tự động phát hành vé điện tử (`e_tickets`) cho từng hành khách trên từng chặng bay, gửi Email xác nhận và phát thông báo In-app (`BOOKING_CONFIRMED`, `ETICKET_ISSUED`). |
| **Basic Flow** | 1. CUSTOMER mở màn hình **Thanh toán** của Booking, chọn phương thức thanh toán (`VNPAY`, `PAYOS`, `VIETQR`, `BANK_TRANSFER`) và nhấn **Thanh toán**.<br>2. Hệ thống kiểm tra Booking đang `PENDING_PAYMENT` và còn trong thời hạn 15 phút.<br>3. Hệ thống tạo bản ghi `payments` với `status = PENDING`, tích hợp với cổng thanh toán tương ứng (ký HMAC-SHA512 tạo URL thanh toán VNPay hoặc gọi API `/v2/payment-requests` của payOS tạo mã VietQR) và trả về đường dẫn/mã QR thanh toán cho CUSTOMER.<br>4. CUSTOMER thực hiện thanh toán trên giao diện cổng thanh toán hoặc quét mã VietQR.<br>5. PAYMENT GATEWAY gọi Callback / IPN (`/api/payments/vnpay/ipn`, `/api/payments/payos/webhook` hoặc `/api/payments/callback`) gửi kết quả giao dịch về hệ thống.<br>6. Hệ thống xác thực chữ ký bảo mật (HMAC) của cổng thanh toán và kiểm tra tính duy nhất của `(gateway_name, gateway_transaction_id)` để chống xử lý trùng lặp.<br>7. Nếu giao dịch thành công (`SUCCESS`), hệ thống cập nhật trong một Transaction: `Payment → SUCCESS`, `Booking → CONFIRMED`, `SeatHold → CONFIRMED`, `FlightSeat → BOOKED`, `UserVoucher → USED`, đồng thời phát hành `ETicket`, gửi Email và phát thông báo In-app. |
| **Alternative Flow** | `5a.` Trình duyệt của CUSTOMER quay về từ Return URL (`/vnpay/return`, `/payos/return`) hoặc gọi đồng bộ trạng thái (`/api/payments/{paymentId}/payos/sync`) → Hệ thống đối chiếu trạng thái giao dịch và chuyển hướng khách về màn hình kết quả thanh toán. |
| **Exceptional Flow** | `2a.` Booking đã hết hạn (`payment_expires_at < now()`) hoặc không ở trạng thái `PENDING_PAYMENT` → Hệ thống từ chối khởi tạo thanh toán (`1006`).<br>`6a.` Chữ ký HMAC từ cổng thanh toán không hợp lệ → Hệ thống từ chối xử lý Callback.<br>`6b.` Callback trùng `gateway_transaction_id` đã xử lý trước đó → Hệ thống bỏ qua an toàn (Idempotent) và vẫn trả phản hồi hợp lệ cho cổng.<br>`7a.` Giao dịch thất bại hoặc bị khách hủy trên cổng (`FAILED`) → Hệ thống cập nhật `Payment → FAILED`, giữ nguyên `Booking` ở `PENDING_PAYMENT` để khách có thể thử lại (`PAY-02`). |
| **Priority** | 1 (Critical) |

---

#### `PAY-02` — Retry Payment (Thử lại thanh toán)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `PAY-02` |
| **UC Name** | Retry Payment |
| **Description** | Cho phép `CUSTOMER` thực hiện lại giao dịch thanh toán (hoặc đổi phương thức thanh toán) cho đơn đặt vé đang ở trạng thái `PENDING_PAYMENT` khi lần thanh toán trước thất bại hoặc bị gián đoạn và đơn vẫn còn trong thời hạn 15 phút. |
| **Actor** | CUSTOMER / PAYMENT GATEWAY |
| **Pre-condition** | 1. Booking vẫn đang ở trạng thái `PENDING_PAYMENT` và `now() < payment_expires_at`.<br>2. Chưa có giao dịch `Payment` nào của Booking đạt trạng thái `SUCCESS`. |
| **Post-condition** | 1. Một lượt giao dịch `payments` mới được tạo với chỉ số `retry_count` tăng lên.<br>2. Nếu thanh toán thành công, Booking chuyển sang `CONFIRMED` và xuất vé điện tử như `PAY-01`. |
| **Basic Flow** | 1. CUSTOMER tại màn hình Thanh toán thất bại hoặc Chi tiết đặt chỗ chọn **Thanh toán lại**.<br>2. CUSTOMER có thể giữ nguyên hoặc chọn phương thức thanh toán khác (`VNPAY` / `PAYOS` / `VIETQR`).<br>3. Hệ thống kiểm tra Booking vẫn còn hạn thanh toán (`payment_expires_at > now()`).<br>4. Hệ thống đánh dấu lượt thanh toán `PENDING` cũ (nếu có) thành `FAILED`, tạo bản ghi `payments` mới với `retry_count = số lần thử trước` và sinh liên kết/mã QR thanh toán mới.<br>5. CUSTOMER hoàn tất thanh toán và hệ thống xác nhận đơn theo đúng luồng `PAY-01`. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `3a.` Đơn đặt vé đã quá hạn 15 phút (`EXPIRED`) → Hệ thống từ chối thanh toán lại, thông báo đơn đã hết hạn giữ chỗ và yêu cầu khách đặt đơn mới. |
| **Priority** | 2 (High) |

---

#### `PAY-03` — View Payment Detail (Xem chi tiết giao dịch thanh toán)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `PAY-03` |
| **UC Name** | View Payment Detail |
| **Description** | Cho phép `CUSTOMER` xem thông tin giao dịch thanh toán của đơn đặt vé thuộc sở hữu của mình, hoặc `STAFF`/`ADMIN` xem chi tiết giao dịch thanh toán phục vụ đối soát (`GET /api/payments/{paymentId}`). |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Actor có quyền `PAYMENT_READ_SELF` (CUSTOMER) hoặc `BOOKING_READ` (STAFF/ADMIN).<br>2. Giao dịch thanh toán tồn tại. |
| **Post-condition** | 1. Thông tin chi tiết giao dịch (`amount`, `currency`, `payment_method`, `gateway_name`, `gateway_transaction_id`, `status`, `retry_count`, `created_at`, `paid_at`) được hiển thị. |
| **Basic Flow** | 1. Actor chọn xem chi tiết giao dịch thanh toán từ đơn đặt vé.<br>2. Hệ thống kiểm tra quyền truy cập và quyền sở hữu Booking liên kết với Payment.<br>3. Hệ thống truy vấn bản ghi `payments` và trả về chi tiết giao dịch. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` CUSTOMER truy cập giao dịch thanh toán của người dùng khác → Hệ thống chặn truy cập (`1003`/`1004`). |
| **Priority** | 2 (High) |

---

#### `TKT-01` — Issue & View E-Ticket (Phát hành & Xem Vé điện tử)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `TKT-01` |
| **UC Name** | Issue & View E-Ticket |
| **Description** | Hệ thống tự động phát hành vé điện tử (`e_tickets`) cho từng hành khách trên từng chặng bay ngay khi đơn đặt vé được thanh toán thành công (`CONFIRMED`), và cho phép `CUSTOMER` / `STAFF` / `ADMIN` xem danh sách vé điện tử của đơn (`GET /api/bookings/{bookingId}/e-tickets`). |
| **Actor** | SYSTEM (Phát hành) / CUSTOMER, STAFF, ADMIN (Xem vé) |
| **Pre-condition** | 1. Đơn đặt vé đã được thanh toán thành công (`booking.status == CONFIRMED`).<br>2. Người xem có quyền `ETICKET_READ_SELF` (chủ sở hữu đơn) hoặc `BOOKING_READ` (STAFF/ADMIN). |
| **Post-condition** | 1. Mỗi cặp `(booking_segment_id, passenger_id)` có đúng 1 bản ghi `e_tickets` với mã vé `ticket_code` duy nhất, trạng thái `ISSUED` và thời điểm phát hành `issued_at`. |
| **Basic Flow** | 1. **Phát hành tự động:** Ngay khi `PAY-01` xác nhận thanh toán `SUCCESS`, hệ thống duyệt qua từng chặng bay (`booking_segments`) và từng hành khách (`passengers`) của Booking, sinh mã vé `ticket_code` duy nhất, gắn ghế `flight_seat_id` tương ứng (hoặc `null` đối với `INFANT`) và lưu vào bảng `e_tickets` với `status = ISSUED`.<br>2. **Xem vé điện tử:** Actor mở đơn đặt vé đã `CONFIRMED` và chọn **Xem vé điện tử** (`GET /api/bookings/{bookingId}/e-tickets`).<br>3. Hệ thống kiểm tra quyền sở hữu/quyền quản trị và truy vấn danh sách `e_tickets` của Booking.<br>4. Hệ thống hiển thị thẻ vé điện tử gồm: Mã vé (`ticket_code`), Mã PNR (`booking_code`), Số hiệu chuyến bay, Tuyến bay, Giờ bay, Họ tên & Loại hành khách, Hạng vé, Số ghế và Mã QR xác thực. |
| **Alternative Flow** | `4a.` CUSTOMER tải xuống hoặc in thẻ vé điện tử. |
| **Exceptional Flow** | `3a.` Đơn đặt vé chưa ở trạng thái `CONFIRMED` hoặc người xem không phải chủ sở hữu đơn → Hệ thống từ chối hiển thị. |
| **Priority** | 1 (Critical) |

---

#### `TKT-02` — Verify E-Ticket via QR Code (Xác thực Vé điện tử qua Mã QR)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `TKT-02` |
| **UC Name** | Verify E-Ticket via QR Code |
| **Description** | Cho phép quét mã QR trên vé điện tử hoặc tra cứu qua endpoint công khai (`GET /api/public/e-tickets/verify?ticket_code=...`) để kiểm tra tính hợp lệ của vé điện tử mà vẫn bảo vệ thông tin cá nhân nhạy cảm (ẩn một phần họ tên/giấy tờ PII). |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Có mã vé điện tử (`ticket_code`) cần kiểm tra. |
| **Post-condition** | 1. Trạng thái hiệu lực của vé (`ISSUED` hoặc `CANCELLED`), thông tin chuyến bay, chặng bay, số ghế và tên hành khách đã được che một phần (masked PII) được hiển thị. |
| **Basic Flow** | 1. Người dùng quét mã QR trên vé điện tử hoặc gửi yêu cầu xác thực kèm `ticket_code`.<br>2. Hệ thống tra cứu bản ghi `e_tickets` theo `ticket_code` cùng thông tin `Booking`, `BookingSegment`, `Flight`, `Passenger` và `FlightSeat`.<br>3. Hệ thống che bớt thông tin định danh nhạy cảm (PII masking) và trả về kết quả xác thực vé (`ETicketVerifyResponse`). |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` Mã vé `ticket_code` không tồn tại trong hệ thống → Hệ thống trả lỗi `1004 (RESOURCE_NOT_FOUND)`. |
| **Priority** | 2 (High) |

---

### 4.3 Nhóm Thông báo & Bảng điều khiển Thống kê (`NOTI-01..02`, `DASH-01..02`)

#### `NOTI-01` — Generate & Send Notification (Phát thông báo tự động theo sự kiện)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `NOTI-01` |
| **UC Name** | Generate & Send Notification |
| **Description** | Hệ thống tự động khởi tạo thông báo In-app lưu vào bảng `notifications` (có khóa chống trùng `dedupe_key`) và gửi Email cho người dùng khi xảy ra các sự kiện nghiệp vụ quan trọng (chuyến bay, đặt vé, vé điện tử, voucher và **chat hỗ trợ trực tuyến**), đồng thời tự động xóa cứng thông báo cũ quá 90 ngày. |
| **Actor** | SYSTEM |
| **Pre-condition** | 1. Phát sinh một trong các sự kiện nghiệp vụ:<br>   - **Nhóm Chuyến bay / Đặt vé / Voucher (In-app & Email):** `FLIGHT_SCHEDULE_CHANGED`, `FLIGHT_DELAYED`, `FLIGHT_CANCELLED`, `BOOKING_PAYMENT_EXPIRING`, `BOOKING_EXPIRED`, `BOOKING_CONFIRMED`, `BOOKING_CANCELLED`, `ETICKET_ISSUED`, `VOUCHER_ASSIGNED`, `VOUCHER_EXPIRING`.<br>   - **Nhóm Chat Hỗ trợ Trực tuyến (In-app only — `V29`):** `CHAT_MESSAGE` (khách nhắn tin / admin hoặc staff phản hồi), `CHAT_CONVERSATION_ASSIGNED` (admin chuyển tiếp hội thoại cho nhân viên). |
| **Post-condition** | 1. Bản ghi `notifications` được lưu cho `user_id` nhận thông báo (không tự thông báo cho chính người thao tác) với `is_read = false` và `link_url` điều hướng sâu, không bị trùng lặp nhờ cặp khóa duy nhất `(user_id, dedupe_key)`. |
| **Basic Flow** | 1. Khi dịch vụ nghiệp vụ (`FlightService`, `BookingService`, `PaymentService`, `ETicketService`, `VoucherService`, `ChatService`) hoặc tiến trình định kỳ phát hiện sự kiện, dịch vụ gọi `NotificationService.notify(...)` kèm `user_id`, `type`, `title`, `body`, `link_url` và `dedupe_key`.<br>2. Hệ thống kiểm tra cặp `(user_id, dedupe_key)` chưa tồn tại trong bảng `notifications`.<br>3. Hệ thống lưu bản ghi thông báo mới với `is_read = false`, `created_at = now()`.<br>4. Đối với các sự kiện giao dịch trọng yếu (xác nhận đặt vé, phát hành vé điện tử, khôi phục mật khẩu), hệ thống đồng thời gửi Email qua `MailService`; các sự kiện chat (`CHAT_MESSAGE`, `CHAT_CONVERSATION_ASSIGNED`) chỉ phát In-app. |
| **Alternative Flow** | `1a.` Tiến trình dọn dẹp chạy định kỳ hàng ngày tự động xóa cứng (`DELETE`) các bản ghi `notifications` có `created_at` cũ hơn 90 ngày. |
| **Exceptional Flow** | `2a.` Sự kiện có cùng `(user_id, dedupe_key)` đã được phát trước đó → Hệ thống bỏ qua không tạo bản ghi trùng lặp. |
| **Priority** | 2 (High) |

---

#### `NOTI-02` — View & Mark Notifications Read (Xem & Đánh dấu đã đọc thông báo)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `NOTI-02` |
| **UC Name** | View & Mark Notifications Read |
| **Description** | Cho phép người dùng đã đăng nhập kiểm tra số lượng thông báo chưa đọc định kỳ mỗi 60 giây (`GET /api/notifications/unread-count`), xem danh sách thông báo của mình (`GET /api/notifications`) và đánh dấu một hoặc tất cả thông báo là đã đọc (`PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all`). |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Người dùng đã đăng nhập và có quyền `NOTIFICATION_READ_SELF`. |
| **Post-condition** | 1. Số lượng thông báo chưa đọc và danh sách thông báo của chính người dùng được hiển thị; trạng thái `is_read = true` và `read_at = now()` được cập nhật khi người dùng đánh dấu đã đọc. |
| **Basic Flow** | 1. Giao diện người dùng tự động gọi `GET /api/notifications/unread-count` định kỳ mỗi 60 giây để cập nhật huy hiệu số lượng thông báo chưa đọc trên biểu tượng chuông.<br>2. Người dùng nhấn vào biểu tượng chuông hoặc mở trang Thông báo (`GET /api/notifications`).<br>3. Hệ thống truy vấn danh sách thông báo của `user_id` hiện tại theo thứ tự `created_at DESC`.<br>4. Người dùng nhấn vào một thông báo (`PATCH /api/notifications/{id}/read`) hoặc chọn **Đánh dấu tất cả đã đọc** (`PATCH /api/notifications/read-all`).<br>5. Hệ thống kiểm tra quyền sở hữu thông báo, cập nhật `is_read = true`, `read_at = now()` và điều hướng người dùng tới `link_url` (nếu có). |
| **Alternative Flow** | `3a.` Người dùng lọc chỉ xem các thông báo chưa đọc (`unread = true`). |
| **Exceptional Flow** | `5a.` Người dùng cố tình đánh dấu đã đọc trên `notification_id` của tài khoản khác → Hệ thống từ chối và trả lỗi `1003`/`1004`. |
| **Priority** | 2 (High) |

---

#### `DASH-01` — View Operational Dashboard & `DASH-02` — View Overview & Revenue Dashboard

| Hạng mục | Nội dung đặc tả (`DASH-01` & `DASH-02`) |
| :--- | :--- |
| **UC ID** | `DASH-01` (Operational Dashboard), `DASH-02` (Overview & Revenue Dashboard) |
| **UC Name** | View Operational Dashboard / View Overview & Revenue Dashboard |
| **Description** | Cung cấp hai cấp độ bảng điều khiển thống kê theo phân quyền:<br>- **`DASH-01` (`GET /api/admin/dashboard/operational`):** Dành cho `STAFF` và `ADMIN`, hiển thị chỉ số vận hành chuyến bay trong ngày/sắp khởi hành, tỷ lệ lấp đầy ghế và trạng thái vận hành (tuyệt đối không lộ số liệu doanh thu tài chính cho `STAFF`).<br>- **`DASH-02` (`GET /api/admin/dashboard`):** Chỉ dành cho `ADMIN`, hiển thị toàn bộ chỉ số tổng quan, tổng doanh thu, doanh thu theo thời gian/hãng bay và thống kê số lượng Booking theo trạng thái. |
| **Actor** | - `DASH-01`: STAFF / ADMIN (`DASHBOARD_READ_OPERATIONAL`)<br>- `DASH-02`: ADMIN (`DASHBOARD_READ`) |
| **Pre-condition** | 1. Actor đã đăng nhập và có đúng Permission tương ứng. |
| **Post-condition** | 1. Các chỉ số thống kê và biểu đồ được tổng hợp chính xác từ dữ liệu thực tế theo phạm vi quyền của Actor. |
| **Basic Flow** | 1. Actor mở màn hình **Bảng điều khiển (Dashboard)** sau khi đăng nhập vào khu vực quản trị.<br>2. Hệ thống kiểm tra quyền hạn của Actor:<br>   - Nếu gọi `DASH-01` (`DASHBOARD_READ_OPERATIONAL`): Hệ thống tổng hợp số chuyến bay theo trạng thái (`SCHEDULED`, `BOARDING`, `DELAYED`, `DEPARTED`, `CANCELLED`), danh sách chuyến bay sắp khởi hành và số lượng ghế trống/đã đặt.<br>   - Nếu gọi `DASH-02` (`DASHBOARD_READ`): Hệ thống tổng hợp thêm tổng doanh thu từ các giao dịch `Payment` thành công (`SUCCESS`), tổng số Booking theo từng trạng thái (`CONFIRMED`, `PENDING_PAYMENT`, `CANCELLED`, `EXPIRED`) và thống kê tăng trưởng.<br>3. Hệ thống hiển thị các thẻ chỉ số (KPI Cards), bảng chuyến bay và biểu đồ trực quan. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` `STAFF` gọi endpoint tổng quan doanh thu `DASH-02` (`/api/admin/dashboard`) → Hệ thống chặn truy cập và trả lỗi `1003 (ACCESS_DENIED)` (HTTP 403). |
| **Priority** | 2 (High) |

---

### 4.4 Nhóm Hỗ trợ Trực tuyến Thời gian thực & Thông báo Chat (`CHAT-01..06`)

#### `CHAT-01` — Open or Resume Customer Support Conversation (Mở / Tái sử dụng Hội thoại Hỗ trợ)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-01` |
| **UC Name** | Open or Resume Customer Support Conversation |
| **Description** | Cho phép `CUSTOMER` đã đăng nhập mở Floating Chat Widget để tạo mới cuộc hội thoại hỗ trợ hoặc tải lại cuộc hội thoại đang hoạt động (`WAITING`/`OPEN`), kèm cơ chế tự động phân bổ (Hybrid Auto-Routing) nếu có nhân viên trực tuyến trên Redis. |
| **Actor** | CUSTOMER (`CHAT_SELF`), SYSTEM |
| **Pre-condition** | 1. Khách hàng đã đăng nhập với vai trò `CUSTOMER` và có quyền `CHAT_SELF`.<br>2. Kết nối WebSocket STOMP (`/ws`) đã xác thực qua header `Authorization: Bearer <token>` trên khung `CONNECT`. |
| **Post-condition** | 1. Trả về hội thoại đang hoạt động duy nhất của khách hàng (`uq_chat_conv_one_active_per_customer`).<br>2. Nếu tạo mới và có nhân viên online: hội thoại ở trạng thái `OPEN`, gán `assigned_staff_id` cho nhân viên ít việc nhất, tạo tin nhắn `SYSTEM_NOTICE` và phát sự kiện `CONVERSATION_CREATED` tới `/topic/chat/queue`.<br>3. Nếu không có nhân viên online: hội thoại ở trạng thái `WAITING` trong hàng chờ chung. |
| **Basic Flow** | 1. Khách hàng nhấn biểu tượng Floating Chat Widget ở góc dưới màn hình.<br>2. Giao diện gọi `POST /api/chat/conversations` (có thể kèm `booking_id` ngữ cảnh).<br>3. Hệ thống kiểm tra xem khách hàng đã có hội thoại `WAITING`/`OPEN` hay chưa; nếu chưa, đọc tập nhân viên trực tuyến từ Redis (`chat:online:staff`).<br>4. Nếu có nhân viên trực tuyến, chọn nhân viên có số hội thoại `OPEN` ít nhất (Least-Busy) để tự động gán (`OPEN`); ngược lại đặt trạng thái `WAITING`.<br>5. Hệ thống tải lịch sử tin nhắn (`GET /api/chat/conversations/{id}/messages`), subscribe kênh `/topic/chat/conversations/{id}` và tự động cuộn xuống tin nhắn mới nhất. |
| **Alternative Flow** | `3a.` Khách hàng đã có sẵn hội thoại `WAITING`/`OPEN` → Hệ thống trả về ngay hội thoại hiện tại (không tạo trùng theo `BR-CHAT-01`).<br>`5a.` Sau khi mất mạng và WebSocket tự kết nối lại, giao diện gọi `GET /api/chat/conversations/{id}/messages?after_id=...` để đồng bộ tin nhắn bị lỡ. |
| **Exceptional Flow** | `2a.` `booking_id` đính kèm không thuộc sở hữu của khách hàng → Hệ thống từ chối để chống IDOR (`1003`/`1004`). |
| **Priority** | 2 (High) |

---

#### `CHAT-02` — Send Realtime Chat Message, Reply Quote, Image & Booking Card (Gửi Tin nhắn Realtime)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-02` |
| **UC Name** | Send Realtime Chat Message, Reply Quote, Image & Booking Card |
| **Description** | Cho phép `CUSTOMER`, `STAFF` hoặc `ADMIN` gửi và nhận tin nhắn thời gian thực qua WebSocket STOMP (`/app/chat.send`) hoặc REST fallback (`POST /api/chat/conversations/{id}/messages`), hỗ trợ văn bản (chống XSS bằng `jsoup`), trích dẫn phản hồi (`reply_to_message_id`), ảnh đính kèm Cloudinary (`POST /api/chat/attachments`) và thẻ đơn đặt vé (`BOOKING_CARD`), kèm trạng thái đang nhập (`TYPING`) và đã đọc (`READ_RECEIPT`). |
| **Actor** | CUSTOMER (`CHAT_SELF`) / STAFF / ADMIN (`CHAT_SUPPORT_REPLY`) |
| **Pre-condition** | 1. Hội thoại đang ở trạng thái `WAITING` hoặc `OPEN` (chưa `CLOSED`).<br>2. Người gửi có quyền gửi vào hội thoại (Customer là chủ hội thoại; Staff là người đang được gán `assigned_staff_id`; Admin có quyền hỗ trợ). |
| **Post-condition** | 1. Bản ghi `chat_messages` được lưu DB (nội dung văn bản đã strip HTML), `chat_conversations` cập nhật `last_message_preview`, `last_message_at` và tăng `unread_*_count` của phía đối diện.<br>2. Sự kiện `MESSAGE_NEW` được phát tức thời tới `/topic/chat/conversations/{id}` và `/topic/chat/queue`.<br>3. Hệ thống phát thông báo In-app (`CHAT_MESSAGE`) tới phía nhận (theo `CHAT-06`). |
| **Basic Flow** | 1. Người dùng nhập nội dung vào ô soạn thảo (có thể chọn trích dẫn 1 tin nhắn trước đó, đính kèm ảnh qua `POST /api/chat/attachments` hoặc chọn `BOOKING_CARD`) và nhấn `Enter` (hoặc nút Gửi).<br>2. Giao diện lập tức xóa trắng ô nhập (`preventDefault()` trên `Enter`, hỗ trợ `Shift+Enter` xuống dòng, an toàn IME) và gửi frame STOMP `/app/chat.send`.<br>3. Backend xác thực quyền sở hữu/phụ trách, kiểm tra `reply_to_message_id` (nếu có) thuộc cùng hội thoại và chưa bị xóa, làm sạch nội dung bằng `jsoup`.<br>4. Backend lưu tin nhắn vào `chat_messages`, cập nhật metadata của `chat_conversations`, broadcast `MESSAGE_NEW` và kích hoạt tạo thông báo In-app `CHAT_MESSAGE`.<br>5. Cả hai phía nhận tin nhắn realtime và tự động cuộn khung chat xuống cuối. |
| **Alternative Flow** | `1a.` Khi người dùng đang gõ, giao diện gửi `/app/chat.typing` để phía đối diện hiển thị trạng thái *"đang nhập..."*.<br>`5a.` Khi người nhận mở/xem hội thoại, giao diện gửi `/app/chat.read` (hoặc `POST /api/chat/conversations/{id}/read`) để reset bộ đếm chưa đọc và phát `READ_RECEIPT`. |
| **Exceptional Flow** | `3a.` `STAFF B` cố gửi tin vào hội thoại `OPEN` đang do `STAFF A` phụ trách → Hệ thống chặn gửi tin chéo (`1003 ACCESS_DENIED`).<br>`3b.` Hội thoại đã ở trạng thái `CLOSED` hoặc `reply_to_message_id` không thuộc cùng hội thoại → Hệ thống trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`. |
| **Priority** | 2 (High) |

---

#### `CHAT-03` — Claim Waiting Conversation from Support Queue (Tiếp nhận Hội thoại Chống Tranh chấp)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-03` |
| **UC Name** | Claim Waiting Conversation from Support Queue |
| **Description** | Cho phép `STAFF` hoặc `ADMIN` bấm **Tiếp nhận** một cuộc hội thoại đang ở hàng chờ chung (`WAITING`) trong màn hình **Support Chat Inbox** với cơ chế cập nhật SQL nguyên tử chống tranh chấp khi nhiều nhân viên bấm cùng lúc. |
| **Actor** | STAFF / ADMIN (`CHAT_SUPPORT_REPLY`) |
| **Pre-condition** | 1. Nhân viên đã đăng nhập, có quyền `CHAT_SUPPORT_REPLY` và đang xem tab `WAITING` tại `/admin/support-chat`.<br>2. Hội thoại đang ở trạng thái `WAITING` và `assigned_staff_id IS NULL`. |
| **Post-condition** | 1. Hội thoại chuyển sang `OPEN`, `assigned_staff_id = currentStaffId`, `assigned_at = now()`, `version = version + 1`.<br>2. Sự kiện `CONVERSATION_ASSIGNED` được broadcast tới `/topic/chat/queue` để gỡ hội thoại khỏi hàng chờ của các nhân viên khác ngay lập tức. |
| **Basic Flow** | 1. Nhân viên chọn một hội thoại ở tab **Chờ tiếp nhận (`WAITING`)** và bấm nút **Tiếp nhận** (`POST /api/chat/conversations/{id}/assign`).<br>2. Backend thực thi câu lệnh Atomic Conditional SQL Update (`WHERE id = :id AND status = 'WAITING' AND assigned_staff_id IS NULL AND is_deleted = false`).<br>3. Nếu `updatedRows = 1`, hệ thống tạo tin nhắn `SYSTEM_NOTICE`, broadcast `CONVERSATION_ASSIGNED` tới `/topic/chat/queue` và mở khóa khung soạn thảo cho nhân viên vừa tiếp nhận. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `3a.` Nhân viên khác đã tiếp nhận trước đó (`updatedRows = 0`) → Backend trả lỗi `409 Conflict` (`CONVERSATION_ALREADY_ASSIGNED` / mã `1005` hoặc `1006`) kèm thông báo hội thoại đã có người phụ trách. |
| **Priority** | 2 (High) |

---

#### `CHAT-04` — Release or Close Support Conversation (Trả về Hàng chờ / Đóng Hội thoại)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-04` |
| **UC Name** | Release or Close Support Conversation |
| **Description** | Cho phép nhân viên đang phụ trách (hoặc `ADMIN`) trả hội thoại đang mở về lại hàng chờ chung (`POST /api/chat/conversations/{id}/release`) khi chưa thể tiếp tục xử lý, hoặc đóng hội thoại (`POST /api/chat/conversations/{id}/close`) khi đã giải quyết xong yêu cầu của khách hàng. |
| **Actor** | STAFF / ADMIN (`CHAT_SUPPORT_REPLY`) |
| **Pre-condition** | 1. Hội thoại đang ở trạng thái `OPEN` (đối với `release`) hoặc `WAITING`/`OPEN` (đối với `close`).<br>2. Người thao tác là nhân viên đang phụ trách hội thoại hoặc `ADMIN` có quyền `CHAT_SUPPORT_REASSIGN`. |
| **Post-condition** | 1. Với `release`: `status = 'WAITING'`, `assigned_staff_id = NULL`, tạo `SYSTEM_NOTICE` và phát `CONVERSATION_RELEASED` tới `/topic/chat/queue`.<br>2. Với `close`: `status = 'CLOSED'`, `closed_at = now()`, `closed_by = currentUserId`, tạo `SYSTEM_NOTICE` và phát `CONVERSATION_CLOSED` tới `/topic/chat/queue`. |
| **Basic Flow** | 1. Trong màn hình **Support Chat Inbox**, nhân viên bấm **Trả về hàng chờ** hoặc **Đóng hội thoại** và xác nhận.<br>2. Backend kiểm tra quyền phụ trách và trạng thái hiện tại của hội thoại.<br>3. Backend cập nhật trạng thái trong giao dịch `@Transactional`, lưu `SYSTEM_NOTICE` và broadcast sự kiện realtime tương ứng để cập nhật giao diện khách hàng và hộp thư hỗ trợ. |
| **Alternative Flow** | `3a.` Sau khi hội thoại đóng (`CLOSED`), nếu khách hàng cần hỗ trợ tiếp ở lần sau sẽ mở một hội thoại mới (`CHAT-01`). |
| **Exceptional Flow** | `2a.` `STAFF` không phải người đang phụ trách cố thao tác `release`/`close` → Hệ thống từ chối (`1003 ACCESS_DENIED`). |
| **Priority** | 2 (High) |

---

#### `CHAT-05` — Forward / Reassign Conversation to Staff (Admin Chuyển tiếp Hội thoại cho Nhân viên)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-05` |
| **UC Name** | Forward / Reassign Conversation to Staff |
| **Description** | Cho phép `ADMIN` xem danh sách nhân viên hỗ trợ đang hoạt động kèm trạng thái trực tuyến và số hội thoại đang mở (`GET /api/chat/agents`), sau đó chuyển tiếp/chuyển giao hội thoại (`WAITING` hoặc `OPEN`) cho một nhân viên cụ thể (`POST /api/chat/conversations/{id}/reassign`) và tự động phát thông báo In-app `CHAT_CONVERSATION_ASSIGNED` cho nhân viên đích. |
| **Actor** | ADMIN (`CHAT_SUPPORT_REASSIGN`), STAFF (người nhận), SYSTEM |
| **Pre-condition** | 1. Người thao tác có vai trò `ADMIN` và quyền `CHAT_SUPPORT_REASSIGN`.<br>2. Hội thoại chưa bị đóng (`status != CLOSED`).<br>3. Tài khoản `target_staff_id` tồn tại, đang hoạt động (`is_active = true`) và thuộc vai trò hỗ trợ (`STAFF`/`ADMIN`). |
| **Post-condition** | 1. Hội thoại cập nhật `assigned_staff_id = target_staff_id`, `status = 'OPEN'`, `assigned_at = now()`.<br>2. Tin nhắn hệ thống `SYSTEM_NOTICE` được ghi nhận trong hội thoại; sự kiện `CONVERSATION_ASSIGNED` được broadcast tới `/topic/chat/queue`.<br>3. Nhân viên đích nhận được thông báo In-app loại `CHAT_CONVERSATION_ASSIGNED` kèm `link_url = /admin/support-chat?conversationId={id}`. |
| **Basic Flow** | 1. `ADMIN` mở hội thoại tại **Support Chat Inbox** và bấm nút **Chuyển giao / Chuyển tiếp**.<br>2. Giao diện gọi `GET /api/chat/agents` hiển thị danh sách nhân viên kèm chấm trạng thái Online và số hội thoại `OPEN` hiện tại.<br>3. `ADMIN` chọn nhân viên đích (`target_staff_id`) và xác nhận (`POST /api/chat/conversations/{id}/reassign`).<br>4. Backend cập nhật `assigned_staff_id`, lưu `SYSTEM_NOTICE` (lấy `noticeMessageId`), broadcast `CONVERSATION_ASSIGNED` tới `/topic/chat/queue`.<br>5. Nếu `target_staff_id != adminId`, Backend gọi `NotificationService` tạo thông báo `CHAT_CONVERSATION_ASSIGNED` cho nhân viên đích với `dedupe_key = chat:reassign:{conversationId}:msg:{noticeMessageId}`. |
| **Alternative Flow** | `5a.` `ADMIN` tự gán hội thoại cho chính mình → Bỏ qua phát thông báo cho chính mình (chống self-notification). |
| **Exceptional Flow** | `3a.` `STAFF` không có quyền `CHAT_SUPPORT_REASSIGN` gọi API `/reassign` → Trả lỗi `1003 (ACCESS_DENIED)`.<br>`3b.` Tài khoản đích không tồn tại hoặc đã bị khóa → Trả lỗi `1004`/`1006`. |
| **Priority** | 2 (High) |

---

#### `CHAT-06` — Dispatch & Navigate Chat In-App Notifications (Phát & Điều hướng Thông báo Chat)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `CHAT-06` |
| **UC Name** | Dispatch & Navigate Chat In-App Notifications |
| **Description** | Tự động phát thông báo In-app (không gửi Email) cho 4 luồng sự kiện chat hỗ trợ và cho phép người nhận nhấn vào chuông thông báo (`NotificationBell`) hoặc trang danh sách thông báo để mở thẳng cuộc hội thoại tương ứng. |
| **Actor** | SYSTEM, CUSTOMER, STAFF, ADMIN |
| **Pre-condition** | 1. Phát sinh một trong 4 hành động: (a) Khách hàng gửi tin nhắn; (b) `ADMIN` trả lời khách hàng; (c) `STAFF` trả lời khách hàng; (d) `ADMIN` chuyển tiếp hội thoại cho `STAFF`. |
| **Post-condition** | 1. Bản ghi `notifications` được tạo cho đúng tập người nhận (không tự gửi cho người thao tác), chống trùng theo `dedupe_key`.<br>2. Khi người nhận nhấn vào thông báo, thông báo được đánh dấu đã đọc và giao diện tự động mở đúng cuộc hội thoại theo `link_url`. |
| **Basic Flow** | 1. **Luồng 1 (Khách hàng gửi tin nhắn):** Backend tạo thông báo `CHAT_MESSAGE` (`title = "Tin nhắn mới từ <customerName>"`, `link_url = "/admin/support-chat?conversationId=<id>"`, `dedupe_key = "chat:msg:<messageId>"`) gửi tới `assignedStaff` + các `ADMIN` đang hoạt động (nếu đã gán) hoặc toàn bộ `STAFF` + `ADMIN` đang hoạt động (nếu hội thoại đang ở hàng chờ `WAITING`), khử trùng người nhận.<br>2. **Luồng 2 (`ADMIN` trả lời):** Backend tạo thông báo `CHAT_MESSAGE` (`title = "Quản trị viên <adminName> đã trả lời tin nhắn"`, `link_url = "/?openChat=1&conversationId=<id>"`, `dedupe_key = "chat:msg:<messageId>"`) gửi tới `CUSTOMER`.<br>3. **Luồng 3 (`STAFF` trả lời):** Backend tạo thông báo `CHAT_MESSAGE` (`title = "Nhân viên hỗ trợ <staffName> đã trả lời tin nhắn"`, `link_url = "/?openChat=1&conversationId=<id>"`, `dedupe_key = "chat:msg:<messageId>"`) gửi tới `CUSTOMER`.<br>4. **Luồng 4 (`ADMIN` chuyển tiếp cho `STAFF`):** Backend tạo thông báo `CHAT_CONVERSATION_ASSIGNED` (`title = "Bạn được chuyển tiếp cuộc hội thoại hỗ trợ"`, `body = "<adminName> đã chuyển tiếp hội thoại của khách hàng <customerName> cho bạn."`, `link_url = "/admin/support-chat?conversationId=<id>"`, `dedupe_key = "chat:reassign:<conversationId>:msg:<noticeMessageId>"`) gửi tới `targetStaff`.<br>5. Trên Frontend, chuông thông báo (`NotificationBell`) cập nhật số chưa đọc; khi người nhận nhấn vào thông báo, hệ thống đánh dấu đã đọc và tự động điều hướng mở Floating Chat Widget (với `CUSTOMER`) hoặc chọn đúng `conversationId` trong Support Chat Inbox (với `STAFF`/`ADMIN`). |
| **Alternative Flow** | `5a.` Người nhận xem và nhấn vào thông báo từ trang danh sách thông báo đầy đủ (`/notifications` hoặc `/admin/notifications`) cũng thực hiện đánh dấu đã đọc và điều hướng tương tự. |
| **Exceptional Flow** | `1a.` Người nhận trùng với người gửi (self-notification) hoặc bản ghi `(user_id, dedupe_key)` đã tồn tại → Hệ thống tự động bỏ qua không tạo bản ghi trùng lặp. |
| **Priority** | 2 (High) |

---

## 5. Tổng hợp Quy tắc Nghiệp vụ Phase 3 (Business Rules)

| Mã quy tắc | Nội dung quy tắc |
| :--- | :--- |
| `BR-BOOK-01` | Chỉ `CUSTOMER` đã đăng nhập mới được tạo Booking (`GUEST` chỉ được tìm kiếm chuyến bay và tra cứu đặt chỗ công khai). |
| `BR-BOOK-02` | Mỗi Booking có tối đa 9 hành khách (`ADULT`, `CHILD`, `INFANT`), bắt buộc có ít nhất 1 `ADULT` và số lượng `INFANT ≤ ADULT`. `CHILD` ngồi ghế riêng; `INFANT` ngồi cùng `ADULT` và không có `SeatHold` riêng. |
| `BR-BOOK-03` | Booking mới tạo ở trạng thái `PENDING_PAYMENT` có thời hạn thanh toán 15 phút (`payment_expires_at`). Quá 15 phút chưa thanh toán thành công, hệ thống tự động chuyển Booking sang `EXPIRED`, giải phóng ghế về `AVAILABLE` và hoàn trả `UserVoucher` về `AVAILABLE`. |
| `BR-PRICE-01` | Bảng giá của Booking được chụp cố định (`Price Snapshot`) tại thời điểm đặt theo 4 bước: Giá dòng vé → Giảm khuyến mãi tự động theo dòng vé → Giảm Voucher theo tổng đơn → Cộng phụ thu ghế và hành lý. Hành khách `INFANT` không được hưởng giảm giá Khuyến mãi hay Voucher. |
| `BR-SEAT-01` | Thao tác giữ ghế (`SeatHold`) chỉ do `CUSTOMER` thực hiện và được bảo vệ bằng 3 lớp chống trùng (Redis Distributed Lock + Atomic Conditional SQL Update `@Version` + Partial Unique Index). |
| `BR-PAY-01` | Chỉ khi giao dịch `Payment` đạt trạng thái `SUCCESS` (xác thực chữ ký từ cổng thanh toán và chống trùng theo `gateway_transaction_id`), Booking mới chuyển sang `CONFIRMED`, ghế chuyển sang `BOOKED`, Voucher chuyển sang `USED` và hệ thống mới phát hành `ETicket`. |
| `BR-CANCEL-01` | Hủy Booking (`Cancel Booking`) chỉ chuyển trạng thái đơn sang `CANCELLED` và giải phóng ghế/vé điện tử; hệ thống không có ví tiền hoàn và không tự động hoàn tiền trực tuyến (khách hàng liên hệ đại lý theo chính sách `FareRule` đã chụp). |
| `BR-NOTI-01` | Thông báo In-app được kiểm tra định kỳ mỗi 60 giây (Polling), chống phát trùng bằng khóa `(user_id, dedupe_key)` và tự động xóa cứng sau 90 ngày. |
| `BR-DASH-01` | Phân tách nghiêm ngặt quyền xem thống kê: `STAFF` chỉ xem `Operational Dashboard` (không có số liệu doanh thu); chỉ `ADMIN` mới được xem `Overview & Revenue Dashboard`. |
| `BR-CHAT-01` | Mỗi `CUSTOMER` chỉ có tối đa 01 hội thoại đang hoạt động (`WAITING` hoặc `OPEN`) tại một thời điểm (`uq_chat_conv_one_active_per_customer`). |
| `BR-CHAT-02` | Tạo hội thoại mới áp dụng Hybrid Auto-Routing theo `chat:online:staff` trên Redis (Least-Busy); tiếp nhận từ hàng chờ `WAITING` dùng Atomic Conditional SQL Update chống tranh chấp (`409 Conflict` nếu đã có người nhận). |
| `BR-CHAT-03` | Chống gửi tin chéo khi hội thoại `OPEN` đã gán cho nhân viên khác; chỉ `ADMIN` (`CHAT_SUPPORT_REASSIGN`) được chuyển tiếp hội thoại cho `STAFF`/`ADMIN` khác; tin nhắn văn bản bắt buộc làm sạch HTML bằng `jsoup`. |
| `BR-CHAT-04` | 4 luồng thông báo In-app cho Chat (`CHAT_MESSAGE`, `CHAT_CONVERSATION_ASSIGNED`) không tự thông báo cho chính người gửi, chống trùng bằng `dedupe_key` và điều hướng sâu tới đúng hội thoại khi nhấn. |
