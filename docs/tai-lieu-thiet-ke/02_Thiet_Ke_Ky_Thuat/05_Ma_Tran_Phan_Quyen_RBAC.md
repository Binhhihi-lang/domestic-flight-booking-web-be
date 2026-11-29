# MA TRẬN PHÂN QUYỀN VAI TRÒ & QUYỀN HẠN (ROLE – PERMISSION MATRIX)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Nhóm tài liệu:** Nhóm 2 — Đặc tả Kỹ thuật & Thiết kế Hệ thống (Technical Specification)  
**Cơ chế thực thi:** Slim JWT (`sub`, `roles`, `jti`, `iat`, `exp`) kết hợp bộ nhớ đệm quyền hạn trên Redis (`CachedAuthorities`) và chốt kiểm tra phương thức `@PreAuthorize("hasAuthority('...')")` + Kiểm tra chủ sở hữu (`user_id` Anti-IDOR).

---

## 1. Danh mục 3 Vai trò Hệ thống (`roles`) & Phạm vi Phân vùng URL

| Vai trò (`role.name`) | Đối tượng Gán | Phân vùng URL Được phép Truy cập | Cơ chế Kiểm soát Quyền |
| :--- | :--- | :--- | :--- |
| **`CUSTOMER`** | Khách hàng thành viên đăng ký tài khoản | `/api/public/**`, `/api/auth/**`, `/api/profile/**`, `/api/my-vouchers/**`, `/api/bookings/**`, `/api/payments/**`, `/api/e-tickets/**`, `/api/notifications/**` | Chỉ có các quyền hậu tố `_SELF` (thao tác trên dữ liệu do chính `user_id` của mình sở hữu). Bị chặn hoàn toàn khỏi `/api/admin/**`. |
| **`STAFF`** | Nhân viên vận hành chuyến bay | `/api/public/**`, `/api/auth/**`, `/api/profile/**`, `/api/notifications/**` và các API vận hành trong `/api/admin/**` | Có quyền xem danh mục hạ tầng bay, toàn quyền quản lý chuyến bay (`FLIGHT_*`), bảng giá chuyến (`FLIGHT_FARE_*`), tồn ghế (`SEAT_INVENTORY_*`), xem đơn đặt chỗ/thanh toán toàn hệ thống và xem `DASHBOARD_OPERATIONAL`. |
| **`ADMIN`** | Quản trị viên hệ thống | Toàn bộ các vùng `/api/public/**`, `/api/**` và `/api/admin/**` | Sở hữu đầy đủ mọi Permission quản trị hệ thống, bao gồm quản lý tài khoản người dùng (`USER_*`), phân quyền (`ROLE_*`), toàn bộ danh mục Master Data, Khuyến mãi, Voucher, Tin tức, hủy đơn đặt chỗ và xem `DASHBOARD_OVERVIEW`. |

---

## 2. Ma trận Ánh xạ Chi tiết Quyền hạn (`permissions`) theo Phân hệ

> Ký hiệu: **✔** = Được cấp quyền trong bảng `role_permissions` · **—** = Không được cấp quyền · **(Public)** = Truy cập công khai không cần JWT qua `/api/public/**`.

| Phân hệ (`module`) | Mã Quyền (`permission_key`) | Mô tả Quyền hạn | `GUEST` | `CUSTOMER` | `STAFF` | `ADMIN` |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: |
| **AUTH & PROFILE** | `LOGOUT` | Đăng xuất & thu hồi Access/Refresh Token | — | ✔ | ✔ | ✔ |
| **AUTH & PROFILE** | `PASSWORD_CHANGE_SELF` | Đổi mật khẩu của tài khoản đang đăng nhập | — | ✔ | ✔ | ✔ |
| **AUTH & PROFILE** | `PROFILE_READ_SELF` | Xem thông tin hồ sơ cá nhân của chính mình | — | ✔ | ✔ | ✔ |
| **AUTH & PROFILE** | `PROFILE_UPDATE_SELF` | Cập nhật hồ sơ cá nhân & tải ảnh đại diện | — | ✔ | ✔ | ✔ |
| **USER & RBAC** | `USER_READ` / `USER_READ_DETAIL` | Xem danh sách và chi tiết tài khoản người dùng | — | — | — | ✔ |
| **USER & RBAC** | `USER_CREATE` / `USER_UPDATE` | Tạo mới, cập nhật người dùng, bật/tắt & reset mật khẩu | — | — | — | ✔ |
| **USER & RBAC** | `USER_DELETE` | Xóa mềm tài khoản người dùng (trừ `ADMIN`) | — | — | — | ✔ |
| **USER & RBAC** | `ROLE_READ` | Xem danh mục vai trò và danh sách quyền hạn hệ thống | — | — | — | ✔ |
| **MASTER DATA** | `AIRLINE_READ` | Xem danh sách hãng hàng không trên kênh quản trị | (Public) | (Public) | ✔ | ✔ |
| **MASTER DATA** | `AIRLINE_CREATE` / `UPDATE` / `DELETE` | Thêm, sửa, bật/tắt, xóa mềm hãng hàng không | — | — | — | ✔ |
| **MASTER DATA** | `CITY_READ` / `AIRPORT_READ` | Xem danh mục thành phố và sân bay trên kênh quản trị | (Public) | (Public) | ✔ | ✔ |
| **MASTER DATA** | `CITY_*` / `AIRPORT_CREATE/UPDATE/DELETE` | Thêm, sửa, bật/tắt, xóa mềm thành phố và sân bay | — | — | — | ✔ |
| **MASTER DATA** | `AIRCRAFT_READ` / `SEAT_TYPE_READ` | Xem danh mục tàu bay, loại ghế và sơ đồ ghế mẫu | — | — | ✔ | ✔ |
| **MASTER DATA** | `AIRCRAFT_*` / `SEAT_TYPE_*` / `SEAT_MAP_SAVE` | Quản lý tàu bay, loại ghế và lưu cấu hình sơ đồ ghế mẫu | — | — | — | ✔ |
| **MARKETING & CMS** | `PROMOTION_READ` / `VOUCHER_READ` | Xem danh sách khuyến mãi và voucher trong quản trị | (Public) | (Public) | ✔ | ✔ |
| **MARKETING & CMS** | `PROMOTION_*` / `VOUCHER_CREATE/UPDATE/DELETE/ASSIGN` | Tạo, sửa, xóa mềm khuyến mãi/voucher và cấp phát voucher | — | — | — | ✔ |
| **MARKETING & CMS** | `VOUCHER_CLAIM_SELF` / `VOUCHER_READ_SELF` | Nhận voucher từ kho và xem ví voucher cá nhân | — | ✔ | — | — |
| **MARKETING & CMS** | `NEWS_READ` / `NEWS_CATEGORY_READ` | Xem bài viết và chuyên mục tin tức trong quản trị | (Public) | (Public) | ✔ | ✔ |
| **MARKETING & CMS** | `NEWS_*` / `NEWS_CATEGORY_CREATE/UPDATE/DELETE` | Tạo, sửa, xuất bản/gỡ bài viết và quản lý chuyên mục tin | — | — | — | ✔ |
| **FLIGHT & FARE** | `FLIGHT_READ` | Xem danh sách và chi tiết chuyến bay trong quản trị | (Public) | (Public) | ✔ | ✔ |
| **FLIGHT & FARE** | `FLIGHT_CREATE` / `FLIGHT_UPDATE` | Lập lịch chuyến bay mới, cập nhật lịch/trạng thái & mở bán | — | — | ✔ | ✔ |
| **FLIGHT & FARE** | `FLIGHT_DELETE` | Xóa mềm chuyến bay chưa phát sinh đặt chỗ | — | — | ✔ | ✔ |
| **FLIGHT & FARE** | `FARE_CLASS_READ` / `FARE_RULE_READ` / `BAGGAGE_READ` | Xem danh mục hạng vé, quy định hoàn vé và gói hành lý | (Public) | (Public) | ✔ | ✔ |
| **FLIGHT & FARE** | `FARE_CLASS_*` / `FARE_RULE_*` / `BAGGAGE_CREATE/UPDATE/DELETE` | Thêm, sửa, xóa mềm hạng vé, quy định hoàn vé, gói hành lý | — | — | — | ✔ |
| **FLIGHT & FARE** | `FLIGHT_FARE_READ` / `CREATE` / `UPDATE` / `DELETE` | Thiết lập và cập nhật bảng giá theo từng chuyến bay | — | — | ✔ | ✔ |
| **FLIGHT & FARE** | `SEAT_INVENTORY_READ` / `SAVE` / `BLOCK` | Khởi tạo tồn ghế chuyến bay và khóa/mở khóa ghế vật lý | (Public) | (Public) | ✔ | ✔ |
| **BOOKING & PAY** | `BOOKING_CREATE_SELF` / `BOOKING_UPDATE_SELF` | Tạo đơn đặt vé, nhập hành khách, chọn hành lý, áp voucher | — | ✔ | — | — |
| **BOOKING & PAY** | `BOOKING_READ_SELF` / `BOOKING_CANCEL_SELF` | Xem danh sách/chi tiết và hủy đơn đặt vé của chính mình | (Lookup) | ✔ | — | — |
| **BOOKING & PAY** | `BOOKING_READ` | Xem danh sách và chi tiết toàn bộ đơn đặt vé trong hệ thống | — | — | ✔ | ✔ |
| **BOOKING & PAY** | `BOOKING_CANCEL` | Hủy đơn đặt vé bất kỳ từ giao diện quản trị | — | — | — | ✔ |
| **BOOKING & PAY** | `SEAT_HOLD_SELF` | Chọn ghế và giữ ghế tạm thời 15 phút cho đơn của mình | — | ✔ | — | — |
| **BOOKING & PAY** | `PAYMENT_CREATE_SELF` / `PAYMENT_READ_SELF` | Khởi tạo thanh toán, thanh toán lại (`Retry`) & xem giao dịch | — | ✔ | — | — |
| **BOOKING & PAY** | `PAYMENT_READ` | Xem và đối soát giao dịch thanh toán toàn hệ thống | — | — | ✔ | ✔ |
| **BOOKING & PAY** | `ETICKET_READ_SELF` | Xem vé điện tử (`E-Ticket`) thuộc đơn đặt vé của mình | (QR Public) | ✔ | — | — |
| **BOOKING & PAY** | `ETICKET_READ` | Xem danh sách vé điện tử của mọi đơn đặt chỗ | — | — | ✔ | ✔ |
| **NOTIFICATION & DASH** | `NOTIFICATION_READ_SELF` / `UPDATE_SELF` | Xem danh sách thông báo, đếm chưa đọc & đánh dấu đã đọc | — | ✔ | ✔ | ✔ |
| **NOTIFICATION & DASH** | `DASHBOARD_OPERATIONAL` | Xem Dashboard vận hành chuyến bay và tỷ lệ lấp đầy ghế | — | — | ✔ | ✔ |
| **NOTIFICATION & DASH** | `DASHBOARD_OVERVIEW` | Xem Dashboard tổng quan quản trị và báo cáo doanh thu | — | — | — | ✔ |
