# Vòng đời bản nháp đơn đặt vé — Phương án A (12/12/2026)

Tài liệu ghi lại thay đổi nghiệp vụ/kỹ thuật khi tách **bản nháp** ở bước nhập hành khách thành trạng thái `DRAFT` riêng, thay vì dùng `PENDING_PAYMENT` + `payment_expires_at = NULL` như trước.

---

## 1. Mục tiêu

1. Đơn chỉ được coi là **"chờ thanh toán"** sau khi khách bấm **"Giữ chỗ và thanh toán"** ở bước 4 (Xem lại đơn).
2. Mỗi khách chỉ có **tối đa một bản nháp** — không sinh nhiều đơn nháp qua mỗi lần nhập lại.
3. **Không xóa lịch sử**: mọi đơn (kể cả bản nháp bỏ dở) đều được giữ lại để tra cứu khi khách phàn nàn.

---

## 2. Mô hình trạng thái sau thay đổi

| Trạng thái | Khi nào | Giữ ghế? | Đồng hồ 15 phút? |
|---|---|---|---|
| `DRAFT` | Bước 3 — khách vừa nhập hành khách/chọn ghế | Không | Không chạy |
| `PENDING_PAYMENT` | Khách bấm "Giữ chỗ và thanh toán" ở bước 4 | Có | Bắt đầu |
| `EXPIRED` | Quá 15 phút thanh toán **hoặc** bản nháp bị bỏ dở quá 24 giờ | Đã nhả | Kết thúc |
| `CONFIRMED` | Thanh toán thành công | Đã chốt | Kết thúc |
| `CANCELLED` | Khách/nhân viên hủy đơn | Đã nhả | Kết thúc |

Luồng 5 bước:

```
Bước 1-2: chọn chuyến, chọn ghế (lưu tạm trên trình duyệt)
Bước 3:   POST /api/bookings            → tạo/ghi đè bản nháp DRAFT (chưa giữ ghế)
Bước 4:   POST /api/bookings/{id}/checkout  → DRAFT → PENDING_PAYMENT, bắt đầu 15 phút
          POST /api/bookings/{id}/seats/hold (nếu có chọn ghế)
Bước 5:   POST /api/bookings/{id}/payments  → thanh toán
```

---

## 3. Thay đổi nghiệp vụ

### 3.1. Một bản nháp cho mỗi khách (ghi đè, không tạo thêm)

Khi khách tạo đơn mới ở bước 3:

- Nếu khách đã có bản nháp `DRAFT` sạch (không có bản ghi giữ ghế), hệ thống **dùng lại đúng dòng đó**: xóa hành khách/chặng/hành lý cũ, trả voucher đang giữ, rồi ghi nội dung mới.
- Giữ nguyên `booking_code`, `order_code`, `id`, `created_at`; cập nhật `updated_at`.
- Nếu tồn tại nhiều bản nháp (dữ liệu cũ), các bản dư được chuyển `EXPIRED` (giữ lịch sử), chỉ một bản được tái sử dụng.
- Bản nháp bất thường đã dính bản ghi giữ ghế sẽ không bị ghi đè — được đóng `EXPIRED` và tạo bản nháp mới, tránh lỗi khóa ngoại.

Kết quả: số dòng bản nháp tối đa xấp xỉ số khách đang hoạt động, không tăng theo số lần bấm.

### 3.2. Thời điểm bắt đầu "chờ thanh toán"

`POST /api/bookings/{id}/checkout`:

- Chỉ chấp nhận `DRAFT` hoặc `PENDING_PAYMENT`.
- `DRAFT → PENDING_PAYMENT`, đặt `payment_expires_at = now + 15 phút` **một lần duy nhất**.
- Gọi lặp lại (idempotent) không đổi mốc hết hạn, không ghi DB thêm.

`POST /api/bookings/{id}/seats/hold` cũng tự chuyển `DRAFT → PENDING_PAYMENT` ở lần giữ ghế đầu tiên (tương thích API cũ), dùng chung một hàm `Booking.startPaymentWindow(...)`.

### 3.3. Ẩn bản nháp khỏi danh sách và báo cáo

- `GET /api/bookings` mặc định **không trả `DRAFT`**; chỉ trả khi lọc `?status=DRAFT`.
- `GET /api/admin/bookings` cũng ẩn `DRAFT` mặc định.
- Dashboard vận hành/báo cáo doanh thu loại `DRAFT` khỏi tổng đơn và thống kê trạng thái.
- Danh sách hành khách theo chuyến bay và thông báo thay đổi/hủy chuyến bỏ qua `DRAFT` (bản nháp chưa phải đơn thật).
- Thanh toán khi đơn còn `DRAFT` trả lỗi `1006`: *"Đơn đặt vé chưa xác nhận giữ chỗ..."*.
- Trang "Vé của tôi" gọi riêng `GET /api/bookings?status=DRAFT` để hiển thị mục **"Đơn đang làm dở"** (tối đa 1 đơn/khách). Nút "Tiếp tục đặt vé" mở lại `/booking/seats?bookingId=...` để dựng lại phiên chọn ghế, sau đó mới sang bước xem lại và thanh toán.

### 3.4. Cron dọn dữ liệu — chỉ đổi trạng thái, KHÔNG xóa

Job `releaseExpired()` chạy mỗi 60 giây, gồm 3 nhánh:

1. `PENDING_PAYMENT` có `payment_expires_at < now` → `EXPIRED`, nhả ghế, trả voucher, gửi thông báo hết hạn.
2. `DRAFT` có `updated_at < now - 24 giờ` → `EXPIRED`, ghi `cancel_reason = "Bỏ dở ở bước nhập hành khách"`, **không** gửi thông báo (khách chưa từng vào bước thanh toán).
3. Các bản ghi `seat_holds` lẻ quá `hold_expires_at` → nhả ghế.

> **Thuật ngữ:** *cron* (tác vụ chạy nền theo lịch, ở đây là mỗi 60 giây) · *purge cứng* (xóa vĩnh viễn khỏi cơ sở dữ liệu, không thể khôi phục) · *archive* (đưa dữ liệu cũ sang kho lưu trữ nguội để tra cứu chậm nhưng không nằm trong bảng chính).

---

## 4. Chính sách lưu trữ dữ liệu (3 lớp)

| Loại dữ liệu | Giá trị đối soát | Chính sách hiện tại | Tương lai |
|---|---|---|---|
| `DRAFT` bỏ dở | Thấp (chưa giữ ghế, chưa thanh toán) | Giữ 24h → `EXPIRED`, **giữ dòng** | Có thể purge cứng (xóa vĩnh viễn) sau 90 ngày, chỉ với đơn gốc DRAFT không có payment/seat_hold; mặc định **tắt** |
| `PENDING_PAYMENT → EXPIRED` | Cao (có hành khách, chặng, giữ ghế, có thể có giao dịch thất bại) | Giữ vĩnh viễn | Archive (đưa sang kho lưu trữ) sau 24 tháng |
| `CONFIRMED` / `CANCELLED` | Rất cao (chứng từ bán vé, kế toán) | Giữ vĩnh viễn | Archive sau 5–10 năm |

Dung lượng tham khảo (DB local 12/12/2026): ~5,9 kB cho một đơn trọn đời (gồm hành khách, chặng, thanh toán, giữ ghế và index). 1.000 đơn/ngày ≈ 2 GB/năm. Vì vậy chưa cần xóa; chỉ cần index và archive khi dữ liệu lớn.

---

## 5. Thay đổi kỹ thuật

### 5.1. Database (Flyway `V34__booking_draft_status.sql`)

- Mở rộng CHECK constraint `bookings_status_check` thêm `DRAFT`.
- Chuyển dữ liệu cũ: `PENDING_PAYMENT` + `payment_expires_at IS NULL` → `DRAFT`.
- Thêm index:
  - `idx_bookings_status_updated_at (status, updated_at)` — job dọn nháp.
  - `idx_bookings_status_payment_expires (status, payment_expires_at)` — job hết hạn thanh toán.
  - `idx_bookings_user_status (user_id, status)` — tìm bản nháp hiện hành.

### 5.2. Backend

| File | Thay đổi |
|---|---|
| `entity/BookingStatus.java` | Thêm `DRAFT` |
| `entity/Booking.java` | Trạng thái mặc định `DRAFT`; thêm `startPaymentWindow(now, minutes)` chuyển DRAFT → PENDING và đặt hạn 15 phút một lần |
| `service/BookingService.java` | `create()` tạo/ghi đè bản nháp; `startCheckout()` nhận DRAFT; `findOwnedPendingBooking()` cho phép DRAFT; danh sách mặc định ẩn DRAFT |
| `service/SeatHoldService.java` | `hold()` chuyển DRAFT → PENDING; `expireBooking()` xử lý cả DRAFT (ghi lý do, không thông báo); cron dùng `findByStatusAndUpdatedAtBefore(DRAFT, now-24h)` |
| `service/PaymentService.java` | Từ chối thanh toán DRAFT với thông điệp rõ ràng |
| `service/DashboardService.java` | Loại DRAFT khỏi thống kê/tổng đơn |
| `service/FlightService.java` | Không hiện/không thông báo cho DRAFT |
| `repository/BookingRepository.java` | Thêm truy vấn bản nháp theo `updated_at`; bỏ truy vấn NULL-expiry cũ; thêm đếm loại trừ DRAFT |

### 5.3. Frontend

| File | Thay đổi |
|---|---|
| `core/models/booking.model.ts` | `BookingStatus` thêm `DRAFT`; `payment_expires_at` cho phép `null` |
| `booking-passengers.ts` | Nút bước 3 ghi "Đang tạo đơn..." (không còn "giữ ghế") |
| `booking-review.ts` | Bấm "Giữ chỗ và thanh toán" gọi `checkout` trước, rồi giữ ghế (đơn không chọn ghế vẫn có hạn 15 phút) |
| `booking-payment.ts` | Đơn `DRAFT` hoặc PENDING chưa có hạn → chuyển về bước xem lại |
| `booking-seats.ts` | Cho phép mở lại bản nháp DRAFT để đổi ghế |
| `booking-detail.ts`, `account-bookings.ts`, `bookings.ts`, `booking-lookup.ts` | Nhãn "Bản nháp" cho trạng thái DRAFT |
| `account-bookings.ts/.html/.css` | Mục "Đơn đang làm dở": tải riêng danh sách `DRAFT`, hiện mã đơn, tuyến, giờ bay, tạm tính và nút "Tiếp tục đặt vé" mở lại bước chọn ghế |

### 5.4. API/Postman/tài liệu

- `API_Design_Website_Dat_Ve_May_Bay_v0.4.md`: cập nhật vòng đời DRAFT, endpoint checkout, cron.
- `Database_Design_Domestic_Flight_Booking_v0.5.md` và tài liệu thiết kế CSDL: thêm giá trị DRAFT + index.
- `03_Quy_Tac_Nghiep_Vu_Business_Rules.md`: cập nhật BR-BK-01, BR-HOLD-03.
- Postman: request tạo đơn kỳ vọng `status = DRAFT`; request 05b checkout kỳ vọng `PENDING_PAYMENT`.

---

## 6. Kiểm chứng (lần chạy 12/12/2026)

| Hạng mục | Kết quả thực tế |
|---|---|
| Backend `mvnw test` | **386 pass / 0 fail / 0 error / 0 skip** (46 test class) |
| Frontend `ng test --watch=false` | **280 pass / 280** (55 file) |
| Frontend `ng build --configuration development` | Pass, bundle khởi tạo 2.18 MB |
| Migration | Flyway `V34` success; CHECK constraint có `DRAFT` |
| Tạo bản nháp (API) | HTTP 201, 288 ms → DB `DRAFT`, `payment_expires_at = NULL`, `seat_holds = 0` |
| Tạo lần 2 cùng khách | Trả **cùng id** (62), DB chỉ còn **1 dòng DRAFT**, hành khách cũ được thay bằng dữ liệu mới |
| Danh sách mặc định | `GET /api/bookings` **không chứa** bản nháp; `?status=DRAFT` thì có |
| Thanh toán khi còn DRAFT | HTTP **409**, mã `1006`: “Đơn đặt vé chưa xác nhận giữ chỗ…” |
| Checkout | `DRAFT → PENDING_PAYMENT`, `expires_in = 899` giây |
| Giữ ghế sau checkout | HTTP 200, ghế 7A `HOLD`, DB `holds = 1`; hủy đơn → `holds = 0` |
| Cron dọn nháp | Đặt `updated_at = now() - 25 giờ` → sau ~5 giây job chuyển `EXPIRED`, `cancel_reason = "Bỏ dở ở bước nhập hành khách"`, **vẫn còn 1 hành khách trong DB** (không xóa) |
| Trình duyệt bước 3 | Network chỉ có `POST /api/bookings 201` (không có `/seats/hold`); DB `DRAFT / NULL / 0 holds` |
| Trình duyệt mở trang thanh toán với DRAFT | Tự chuyển về `/booking/review?bookingId=64` |
| Trình duyệt nút bước 4 sau khi F5 | Phát hiện mất lựa chọn ghế tạm trên client → điều hướng về bước chọn ghế (không tạo đơn rác, dữ liệu hành khách vẫn còn trên server) |
| Console trình duyệt | 0 lỗi |

Dữ liệu test đã dọn: các đơn 62, 64 chuyển `CANCELLED`; đơn 63 chuyển `EXPIRED` bởi cron và được giữ lại làm lịch sử.

---

## 7. Ngoại lệ & lưu ý

- Bản nháp **không khóa ghế**: ghế khách chọn ở bước 2 chỉ được giữ khi bấm nút bước 4.
- Nếu khách mở trang thanh toán bằng URL trực tiếp với đơn DRAFT, FE tự đưa về bước xem lại.
- Bản nháp bị bỏ dở quá 24h vẫn tra cứu được trong DB/trang quản trị (trạng thái `EXPIRED`, lý do "Bỏ dở ở bước nhập hành khách").
- Không có thao tác xóa cứng (`DELETE`) nào đối với bảng `bookings` trong mã nguồn hiện tại.
