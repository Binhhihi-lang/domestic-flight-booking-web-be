# Sửa lỗi giờ lệch 7 tiếng, log tiếng Việt, lý do hủy và nút Bỏ lọc — 12/12/2026

Tài liệu ghi lại 4 việc phát sinh khi kiểm tra giao diện ngày 12/12/2026, kèm nguyên nhân gốc và bằng chứng chạy thật.

---

## 1. Giờ hiển thị lệch 7 tiếng (đơn DH1797071057294 hiện `00:24 13/12` thay vì `17:24 12/12`)

### Nguyên nhân gốc

Hệ thống có **hai quy ước trái nhau**:

| Tầng | Thực tế đang làm |
|---|---|
| Database | Lưu `timestamptz` đúng tuyệt đối: đơn tạo lúc `2026-12-12 10:24:17+00` (UTC) = `17:24:17` giờ Việt Nam |
| Backend | JVM chạy múi giờ `Asia/Bangkok` (GMT+7) nên đọc ra `LocalDateTime = 2026-12-12T17:24:17` và trả JSON **không kèm múi giờ** |
| Frontend | Lại coi chuỗi không kèm múi giờ là **UTC**, tự thêm `Z` rồi đổi sang giờ Việt Nam → cộng thêm 7 tiếng lần nữa |

Kết quả: `17:24` → hiểu thành `17:24Z` → hiển thị `00:24` ngày 13/12.

Bằng chứng lấy từ runtime:

- `SHOW timezone` của PostgreSQL: `UTC`.
- `SELECT created_at` của đơn 66 (`DH1797071057294`): `2026-12-12 10:24:17+00`.
- `jcmd <pid> VM.system_properties` của backend đang chạy: `user.timezone=Asia/Bangkok`.
- API trả về: `"created_at":"2026-12-12T17:24:17.293186"` (không có `Z`).
- Trang `/account` trước khi sửa hiện: `Đặt lúc 00:24 13/12/2026`.

### Cách sửa (thống nhất một quy ước: toàn hệ thống dùng giờ Việt Nam)

1. **Backend** — ép múi giờ ngay khi khởi động, không phụ thuộc máy chủ/IDE:
   `DomesticFlightBookingWebBackendApplication.main()` gọi
   `TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Ho_Chi_Minh")))`.
2. **Backend test** — thêm `-Duser.timezone=Asia/Ho_Chi_Minh` vào `argLine` của Surefire để test chạy cùng quy ước.
3. **Frontend** — `parseServerInstant()` hiểu chuỗi không kèm múi giờ là **UTC+7** (thay vì UTC), chuỗi có sẵn `Z`/`+07:00` thì giữ nguyên.
4. **Tài liệu** — cập nhật `API_Design_Website_Dat_Ve_May_Bay_v0.4.md` và `THIET_KE_CHAT_REALTIME_WEBSOCKET.md`: `LocalDateTime` không hậu tố = giờ Việt Nam.

Vì sao chọn giờ Việt Nam thay vì UTC: lịch bay (`scheduled_departure`) là giờ tường (wall-clock) tại sân bay Việt Nam và đang được so sánh trực tiếp với `LocalDateTime.now()` trong `FlightService`. Nếu ép JVM về UTC, các phép so sánh này sẽ lệch 7 giờ. Dùng một múi giờ Việt Nam cho cả lịch bay lẫn mốc tuyệt đối là quy ước nhất quán cho website nội địa.

### Kiểm chứng

- Chạy backend mới với JVM cố tình đặt `-Duser.timezone=UTC`, API vẫn trả `created_at = 2026-12-12T17:24:17` → chứng minh code đã ép đúng múi giờ Việt Nam.
- Trang `/account` sau khi sửa hiện `Đặt lúc 17:24 12/12/2026`.
- Chi tiết đơn 64 hiện `Thời gian hủy: 17:10:59 12/12/2026` (trước là `00:10:59 13/12/2026`).
- Toàn bộ backend: **386 test pass, 0 fail, 0 error, 0 skip**.
- Toàn bộ frontend: **281 test pass / 56 file**, build development pass.

---

## 2. Log backend hiện ký tự lạ, không đúng tiếng Việt

### Nguyên nhân

Đây **không phải lỗi mã nguồn**. Ứng dụng ghi log đúng UTF-8:

- `application.properties` đặt `logging.charset.console=UTF-8`, `logging.charset.file=UTF-8`.
- `pom.xml` đặt `project.build.sourceEncoding=UTF-8`.
- JVM đang chạy có `file.encoding=UTF-8`, `stdout.encoding=UTF-8` (kiểm tra bằng `jcmd`).
- Chuỗi tiếng Việt trong file `.class` đọc ra vẫn đúng (kiểm tra bằng `javap`): `Không tìm thấy role ADMIN — bỏ qua tạo tài khoản...`.
- Khi chạy test trong phiên này, log hiện đúng: `Tạo Loại ghế thành công`, `Đã tạo tài khoản ADMIN...`.

Backend được khởi chạy từ **terminal PowerShell trong IntelliJ** (`powershell.exe` → `cmd.exe` → `mvnw.cmd spring-boot:run`). Đây là Windows PowerShell 5.1, và nó giải mã output của lệnh native bằng `[Console]::OutputEncoding`, **không phải** bằng code page của console.

`chcp 65001` chỉ đổi code page của console, **không cập nhật** `[Console]::OutputEncoding` của tiến trình PowerShell đã chạy. Vì vậy PowerShell vẫn giải mã byte UTF-8 bằng IBM437/Windows-1252 → `Đã` thành `─É├ú`.

Bằng chứng đo được trong phiên này (chạy PowerShell mới dưới code page 437):

```text
# Chỉ chạy chcp 65001:
[Console]::OutputEncoding.WebName  →  IBM437
Kết quả đọc dòng log UTF-8:            ─É├ú tß║ío t├ái khoß║ún ΓÇö Tiß║┐ng Viß╗çt

# Sau khi gán OutputEncoding = UTF8:
[Console]::OutputEncoding.WebName  →  utf-8
Kết quả đọc dòng log UTF-8:            Đã tạo tài khoản — Tiếng Việt
```

### Cách khắc phục

Trong đúng terminal dùng để chạy backend, chạy các lệnh sau **trước** khi chạy Maven:

```powershell
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
$OutputEncoding = [System.Text.UTF8Encoding]::new()
chcp 65001 > $null
```

Sau đó chạy lại `mvnw.cmd ... spring-boot:run`. Nếu muốn khỏi gõ lại mỗi phiên, thêm đúng ba dòng trên vào `$PROFILE` của PowerShell trong IntelliJ. Cách khác: chạy backend từ `cmd.exe` hoặc Windows Terminal/PowerShell 7 (mặc định UTF-8).

Không nên đổi `logging.charset.console` sang bảng mã Windows vì sẽ mất dấu tiếng Việt ở file log.

---

## 3. Lý do hủy `E2E browser cleanup` hiện cho khách hàng

### Sự thật

Chuỗi đó **không phải do cron dọn đơn nháp sinh ra**. Đó là lý do do script kiểm thử bằng trình duyệt truyền vào khi gọi API hủy đơn lúc dọn dữ liệu test. Cron dọn đơn nháp vẫn ghi đúng:

> `Bỏ dở ở bước nhập hành khách`

### Đã xử lý

- Cập nhật 6 đơn test còn sót lý do nội bộ (`E2E browser cleanup`, `E2E cleanup`, `E2E draft reuse cleanup`) thành lý do hiển thị được cho khách:

  ```sql
  UPDATE bookings
  SET cancel_reason = 'Khách hủy đơn chưa thanh toán'
  WHERE cancel_reason LIKE 'E2E%';
  ```

- Kiểm tra lại: `0` dòng còn chứa `E2E`.
- Không xóa đơn nào; toàn bộ lịch sử vẫn còn để tra cứu.
- Quy ước từ nay: script test khi hủy đơn phải dùng lý do tiếng Việt giống người dùng thật, không đưa nhãn kỹ thuật vào dữ liệu hiển thị.

---

## 4. Nút "Bỏ lọc" ở trang Quản lý đặt chỗ

Đã bổ sung giống các trang danh sách khác:

- Chỉ hiện khi có từ khóa hoặc trạng thái đang lọc.
- Bấm sẽ xóa từ khóa, đưa trạng thái về "Tất cả trạng thái", quay về trang 1 và tải lại danh sách.

Kiểm chứng trên trình duyệt tại `/admin/bookings`:

| Thao tác | Kết quả |
|---|---|
| Vừa mở trang | Không có nút `#abk-clear`, danh sách 20 dòng |
| Nhập từ khóa `DH` | Nút hiện với nhãn `filter_alt_off Bỏ lọc` |
| Bấm Bỏ lọc | Từ khóa `''`, trạng thái `''`, nút biến mất, danh sách về 20 dòng |

Có thêm unit test `bookings.spec.ts` cho đúng hành vi này.

---

## 5. Đơn nháp có vào lại thanh toán/giữ chỗ được không?

**Trả lời ngắn: có. Từ ngày 12/12/2026, đơn nháp hiện trong mục "Đơn đang làm dở" ở trang "Vé của tôi" và có nút "Tiếp tục đặt vé".**

Chi tiết:

- Đơn nháp (`DRAFT`) được lưu tối đa 24 giờ. Danh sách vé chính vẫn ẩn `DRAFT`; trang "Vé của tôi" gọi riêng `GET /api/bookings?status=DRAFT` để hiện mục "Đơn đang làm dở".
- Nút "Tiếp tục đặt vé" mở `/booking/seats?bookingId=<id>` để dựng lại phiên chọn ghế từ dữ liệu đơn nháp (chuyến, hạng vé, hành khách), rồi khách đi tiếp sang xem lại đơn.
- Các ghế đã chọn trước đó **chưa được giữ** khi còn `DRAFT` (chỉ giữ khi bấm nút ở bước 4), nên khách chọn lại ghế nếu cần.
- Nếu khách còn đường dẫn `/booking/review?bookingId=<id>`, trang xem lại đơn vẫn mở được; bấm "Giữ chỗ và thanh toán" sẽ chuyển `DRAFT → PENDING_PAYMENT`, bắt đầu đồng hồ 15 phút và giữ ghế.
- Sau 24 giờ không thao tác, cron chuyển đơn nháp sang `EXPIRED` với lý do "Bỏ dở ở bước nhập hành khách".

**Đã triển khai ngày 12/12/2026:** trang "Vé của tôi" gọi riêng `GET /api/bookings?status=DRAFT` và hiển thị mục **"Đơn đang làm dở"** với mã đơn, tuyến, ngày/giờ bay, số hành khách, tạm tính và nút **"Tiếp tục đặt vé"**. Nút này mở `/booking/seats?bookingId=...` để dựng lại phiên chọn ghế (vì ghế chưa được giữ ở trạng thái nháp), sau đó khách đi tiếp sang xem lại đơn và thanh toán.

Kiểm chứng trên trình duyệt với đơn nháp `DH1797082068948`:

| Thao tác | Kết quả |
|---|---|
| Mở `/account` | Hiện mục `Đơn đang làm dở`, đúng mã đơn, `1 hành khách`, `Đặt lúc 20:27 12/12/2026`, tuyến `HAN → SGN`, tạm tính `1.317.500đ` |
| Bấm "Tiếp tục đặt vé" | Chuyển tới `/booking/seats?bookingId=67` |
| Trang chọn ghế | Tải được sơ đồ 194 ghế, có thông tin hành khách, không lỗi |
| Console trình duyệt | 0 lỗi |

---

## 6. Tổng hợp kiểm chứng lần chạy cuối

| Hạng mục | Kết quả |
|---|---|
| Backend test | 386 pass / 0 fail / 0 error / 0 skip |
| Frontend test | 282 pass / 282 (57 file) |
| Frontend build development | Pass, initial 2.18 MB |
| Backend múi giờ | Ép `Asia/Ho_Chi_Minh` dù JVM khởi động với `-Duser.timezone=UTC` |
| API `created_at` đơn 66 | `2026-12-12T17:24:17.293186` |
| `/account` | `Đặt lúc 17:24 12/12/2026` |
| Chi tiết đơn 64 | `Lý do hủy: Khách hủy đơn chưa thanh toán · Thời gian hủy: 17:10:59 12/12/2026` |
| Lý do nội bộ `E2E` còn lại | 0 |
| Nút Bỏ lọc | Hiện khi lọc, xóa sạch khi bấm |
| Danh sách vé của khách | Không chứa `DRAFT`; gọi trực tiếp `/api/bookings/67` vẫn trả `DRAFT` |
