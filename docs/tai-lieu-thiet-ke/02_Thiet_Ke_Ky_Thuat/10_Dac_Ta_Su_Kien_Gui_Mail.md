# Đặc tả Sự kiện Gửi Email (Transactional Email Events)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)
**Ngày lập:** 30/11/2026
**Trạng thái:** E01, E02, E03, E05–E09 đã triển khai — **E04 không làm** (quyết định 30/11/2026)
**Liên quan:** `FR-AUTH-05`, `FR-TKT-01`, `FR-NOT-01`, `00-nghiep-vu-thong-bao.md`

---

## 1. Phạm vi

Email giao dịch (transactional) chỉ gửi cho **khách hàng** — người nhận là chủ tài khoản
sở hữu đơn/voucher hoặc khách có booking trên chuyến bị ảnh hưởng.
**Không gửi email cho STAFF/ADMIN**; cảnh báo nội bộ chỉ dùng In-app.

Kênh gửi chọn bằng `MAIL_PROVIDER` (`smtp` | `brevo` | `mailjet`), nội dung dựng từ
`service/mail/MailTemplates.java` để mọi provider ra cùng một giao diện.

Tắt/bật từng sự kiện bằng `MAIL_EVENTS` (danh sách mã cách nhau dấu phẩy).

---

## 2. Danh sách sự kiện

| Mã | Sự kiện | Mã thông báo | Người nhận | Điểm phát | Template | Ưu tiên | Trạng thái |
|---|---|---|---|---|---|---|---|
| `E01` | Đặt lại mật khẩu | — (`AUTH-04`) | Người yêu cầu | `AuthService.java:251` | `T1` Reset | P0 | ✅ Đã có |
| `E02` | Thanh toán thành công + phát hành vé điện tử | `BOOKING_CONFIRMED`, `ETICKET_ISSUED` | Khách đặt | `ETicketService.java:325` (gọi từ luồng payment) | `T2` Booking | P0 | ✅ Đã có |
| `E03` | Hủy đơn đặt vé | `BOOKING_CANCELLED` | Khách đặt | `BookingService.java:441` | `T3` Cancelled | P0 | ✅ Đã có |
| `E05` | Chuyến bay bị hủy | `FLIGHT_CANCELLED` | Khách có booking trên chuyến | `FlightService.java:559` | `T5` Flight changed | P0 | ✅ Đã có |
| `E06` | Chuyến bay đổi giờ khởi hành/đến | `FLIGHT_SCHEDULE_CHANGED` | Khách có booking trên chuyến | `FlightService.java:591` | `T5` Flight changed | P0 | ✅ Đã có |
| `E07` | Chuyến bay bị trễ | `FLIGHT_DELAYED` | Khách có booking trên chuyến | `FlightService.java:575` | `T5` Flight changed | P2 | ✅ Đã có |
| `E08` | Được tặng voucher | `VOUCHER_ASSIGNED` | Khách nhận | `VoucherService.java:307` | `T6` Voucher | P2 | ✅ Đã có |
| `E09` | Voucher sắp hết hạn (≤ 3 ngày) | `VOUCHER_EXPIRING` | Khách sở hữu | `NotificationService.java:241` | `T6` Voucher | P2 | ✅ Đã có |

> `E04` — đơn hết hạn giữ chỗ 15 phút — **không triển khai**: khách vừa thao tác trên web,
> email gần như không kịp đọc; sự kiện vẫn có thông báo In-app (`BOOKING_EXPIRED`).

### Chỉ In-app, không gửi email

| Mã thông báo | Lý do |
|---|---|
| `BOOKING_PAYMENT_EXPIRING` | Khách đang thao tác trên web đúng thời điểm đó; đây là cảnh báo vận hành cho STAFF (`NotificationService.java:224`, `:227`). Email gần như không kịp đọc trước khi đơn hết hạn. |
| `BOOKING_EXPIRED` | Cùng lý do — chỉ In-app. |

---

## 3. Mẫu thư

| Mã | Dùng cho | Nội dung chính |
|---|---|---|
| `T1` | E01 | Nút đặt lại mật khẩu, liên kết dự phòng, hạn 15 phút |
| `T2` | E02 | Badge thanh toán thành công, khối PNR + tổng tiền, danh sách vé (chặng, chuyến, hành khách, ghế) |
| `T3` | E03 | Mã đơn, lý do hủy, lưu ý chính sách hoàn tiền, liên kết tra cứu đơn |
| `T5` | E05–E07 | Khối "thay đổi chuyến bay" (chuyến, giờ cũ → giờ mới / trạng thái), hướng dẫn liên hệ đổi vé |
| `T6` | E08–E09 | Tên voucher, giá trị, hạn dùng, nút xem ví voucher |

Quy ước chung (đã áp dụng ở `T1`/`T2`): layout table + inline CSS, màu theo token FE
(`#0770cd`, `#05285d`, accent `#ff5e1f`), header có logo nhúng CID, có bản `text/plain` dự phòng,
mọi dữ liệu người dùng `escapeHtml`.

---

## 4. Lệch so với tài liệu hiện tại (cần sửa)

| Tài liệu | Chỗ cần sửa |
|---|---|
| `fe/docs/design/00-nghiep-vu-thong-bao.md` §1 | Đang ghi "Email/SMS/push — Không làm trong Phase 1–3" → **sai**: email là kênh bắt buộc cho E01, E02; nay mở rộng E03–E09 |
| `01_Phan_Tich_Nghiep_Vu/02_Dac_Ta_Yeu_Cau_FR_NFR.md` `FR-NOT-01` | Đang ghi "9 loại sự kiện" → thực tế **10** (V18 thêm `BOOKING_EXPIRED`); bổ sung câu "email là kênh phụ cho các sự kiện P0" |
| `02_Thiet_Ke_Ky_Thuat/02_Thiet_Ke_Kien_Truc_Backend_Frontend.md:25,82` | Chỉ liệt kê `MailService`, `SmtpMailService` → bổ sung `BrevoMailService`, `MailjetMailService`, `MailTemplates` |
| `02_Thiet_Ke_Ky_Thuat/README.md` | Thêm file đặc tả này vào mục lục Nhóm 2 |

---

## 5. Thiết kế triển khai

### 5.1 Điểm móc duy nhất

`NotificationService.notify(...)` là nơi mọi sự kiện đều đi qua và đã có sẵn
`dedupeKey` chống trùng. Sau khi lưu thông báo **mới** thành công, phát một
`ApplicationEvent` (`NotificationCreatedEvent`) chứa `userId`, `type`, `dedupeKey`.

```
notify() -> lưu Notification -> publishEvent(NotificationCreatedEvent)
                                        |
                       NotificationMailListener (@TransactionalEventListener AFTER_COMMIT)
                                        |
                       map NotificationType -> template -> MailService.send...
```

- `AFTER_COMMIT`: không gửi thư cho giao dịch đã rollback.
- `@Async`: không chặn request/callback thanh toán.
- Bọc `try/catch` toàn bộ: gửi thư lỗi **không** được làm hỏng nghiệp vụ (giữ đúng hành vi hiện tại).
- Chỉ gửi khi `notify()` thực sự tạo bản ghi mới → dedupe tự động chặn email trùng (ví dụ callback thanh toán đến 2 lần).

### 5.2 Cấu hình

| Biến | Ý nghĩa | Mặc định |
|---|---|---|
| `MAIL_EVENTS` | Danh sách mã sự kiện bật email, ví dụ `BOOKING_CANCELLED,FLIGHT_CANCELLED` | rỗng (chỉ E01/E02 chạy như hiện tại) |
| `MAIL_ENABLED` | Công tắc tổng | `false` |
| `MAIL_PROVIDER` | `smtp` / `brevo` / `mailjet` | `brevo` |

### 5.3 Giới hạn cần lưu ý

- **Gmail SMTP ≈ 500 thư/ngày.** E05/E06 gửi cho *toàn bộ khách có booking trên chuyến*, một chuyến
  hủy có thể vượt hạn mức → chỉ bật E05/E06 trên SMTP khi lưu lượng nhỏ; lưu lượng lớn phải dùng
  Brevo/Mailjet (API), hoặc gửi theo lô có giới hạn.
- Không gửi email cho tài khoản đã xóa mềm (`is_deleted = true`) hoặc không có email.

### 5.4 (Tùy chọn) Nhật ký gửi

Nếu cần đối soát "khách bảo không nhận được thư", thêm bảng `email_logs`
(`id, user_id, event_code, to_email, provider, status SENT/FAILED, error, created_at`).
Chưa cần cho giai đoạn này — In-app + log của app đủ để tra cứu.

---

## 6. Trạng thái triển khai

| Bước | Nội dung | Trạng thái |
|---|---|---|
| 1 | `NotificationCreatedEvent` + `NotificationMailListener` (`AFTER_COMMIT` + `@Async`) + `MAIL_EVENTS` | ✅ |
| 2 | `E03` Hủy đơn — mẫu `T3` | ✅ |
| 3 | `E05`/`E06`/`E07` Thay đổi chuyến — mẫu `T5` (chung một layout, khác badge) | ✅ |
| 4 | `E08`/`E09` Voucher — mẫu `T6` | ✅ |
| 5 | `E04` Hết hạn giữ chỗ | ⛔ Không làm |
| 6 | Cập nhật 4 tài liệu ở mục 4 | ⏳ Chờ sửa |

Cấu hình mặc định (`application.properties`):

```properties
app.mail.events=${MAIL_EVENTS:BOOKING_CANCELLED,FLIGHT_CANCELLED,FLIGHT_SCHEDULE_CHANGED,FLIGHT_DELAYED,VOUCHER_ASSIGNED,VOUCHER_EXPIRING}
app.web.base-url=${WEB_BASE_URL:http://localhost:4200}
```

Lưu ý: listener bỏ qua `BOOKING_CONFIRMED`, `ETICKET_ISSUED` (đã gửi riêng trong luồng thanh toán)
và `BOOKING_PAYMENT_EXPIRING`, `BOOKING_EXPIRED` — kể cả khi các mã này có trong `MAIL_EVENTS`.

## 7. Kiểm thử

| Loại | Nội dung |
|---|---|
| Unit | Mỗi template dựng đúng nội dung, escape HTML, có bản text |
| Unit | `NotificationMailListenerTest` (7 ca): allowlist, STAFF/ADMIN, user đã xóa, mail tắt, loại chỉ In-app |
| Unit | `dedupeKey` trùng → không tạo thông báo và không gửi email lần 2 |
| Integration | Hủy đơn → 1 email `T3`; job hết hạn → 1 email `T4`; đổi trạng thái chuyến → email cho từng khách có booking |
| Thủ công | Gửi thật qua SMTP, kiểm tra hiển thị tiếng Việt + logo trên Gmail web/Outlook |
