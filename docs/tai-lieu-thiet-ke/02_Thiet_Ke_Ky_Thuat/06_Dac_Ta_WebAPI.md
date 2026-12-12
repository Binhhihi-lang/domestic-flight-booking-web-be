# ĐẶC TẢ GIAO DIỆN LẬP TRÌNH ỨNG DỤNG (WEBAPI DESIGN SPECIFICATION)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Kiến trúc Giao tiếp:** RESTful WebAPI over HTTP/HTTPS · Định dạng JSON (`snake_case`) · Xác thực Bearer JWT (HS256)  
**Căn cứ chuẩn:** Báo cáo Thiết kế Cơ sở Dữ liệu và API & Ma trận Phân quyền RBAC

---

## 1. Kiến trúc Phân vùng URL & Quy chuẩn Hợp đồng Giao tiếp

### 1.1 Ba Vùng Đường dẫn (3 URL Zones)
Đường dẫn gốc (Base Path) của toàn bộ WebAPI là `/api`. Hệ thống phân tách không gian đường dẫn thành **3 vùng** rõ ràng theo đối tượng sử dụng để kiểm soát ranh giới bảo mật ngay từ tầng bộ lọc HTTP (`SecurityFilterChain`):

| Phân vùng | Tiền tố URL (Prefix) | Đối tượng Gọi | Cơ chế Bảo mật | Quy tắc Dữ liệu Trả về |
| :--- | :--- | :--- | :--- | :--- |
| **1. Vùng Công khai (Public Zone)** | `/api/public/**` | Khách vãng lai (`GUEST`) & Khách hàng (`CUSTOMER`) | `permitAll` (Không yêu cầu JWT Token; chỉ mở phương thức đọc `GET`) | Chỉ trả các bản ghi đang hoạt động (`is_active = true`, `status = PUBLISHED`, `sales_status = OPEN`) và chưa xóa mềm (`is_deleted = false`). |
| **2. Vùng Quản trị (Admin Zone)** | `/api/admin/**` | Quản trị viên (`ADMIN`) & Nhân viên vận hành (`STAFF`) | Bắt buộc Bearer JWT + Kiểm tra Permission chi tiết (`@PreAuthorize`) | Phục vụ toàn bộ màn hình quản trị; cho phép tra cứu cả bản ghi `INACTIVE` / `DRAFT` / `CLOSED` chưa xóa mềm. |
| **3. Vùng Cá nhân & Xác thực (Common / Self-Service Zone)** | `/api/**` *(các đường dẫn còn lại)* | Người dùng đã đăng nhập (`CUSTOMER`, `STAFF`, `ADMIN`) & Webhook cổng thanh toán | Bearer JWT + Kiểm tra quyền `_SELF` + Kiểm tra chủ sở hữu `user_id` (chống IDOR) | Phục vụ xác thực (`/api/auth/**`), hồ sơ cá nhân (`/api/profile/**`), ví voucher (`/api/my-vouchers/**`), đặt vé/thanh toán của khách (`/api/bookings/**`, `/api/payments/**`) và thông báo (`/api/notifications/**`). |

---

### 1.2 Quy chuẩn Khung Phản hồi (Standard Response Envelope)

1. **Khung phản hồi chung (`ApiResponse<T>`):** Mọi phản hồi từ hệ thống (cả khi thành công lẫn khi xảy ra lỗi) bắt buộc bọc trong cấu trúc JSON 3 trường cố định (giữ nguyên cả các trường có giá trị `null` để cố định hợp đồng với Frontend):
   ```json
   {
     "code": 1000,
     "message": "Thành công",
     "data": { ... }
   }
   ```
2. **Khung dữ liệu danh sách phân trang (`PageData<T>`):** Mọi API trả về danh sách có phân trang đều đặt đối tượng `PageData<T>` bên trong trường `data`:
   ```json
   {
     "code": 1000,
     "message": "Thành công",
     "data": {
       "items": [ ... ],
       "pagination": {
         "page": 1,
         "size": 10,
         "total_items": 45,
         "total_pages": 5
       }
     }
   }
   ```
3. **Tham số truy vấn danh sách chuẩn (`ListQuery`):**
   - `page` (mặc định `1`, tính từ 1), `size` (mặc định `10`, tối đa `100`), `keyword` (từ khóa tìm kiếm), `sort` (định dạng `<tên_cột_snake_case>,<asc|desc>`, chỉ chấp nhận các cột nằm trong danh sách trắng của từng phân hệ).

---

### 1.3 Bảng Mã Phản hồi & Mã Lỗi Chuẩn (`ErrorCode`)

| Mã (`code`) | Hằng số Định danh | HTTP Status | Ý nghĩa Thiết kế |
| :---: | :--- | :---: | :--- |
| `1000` | `SUCCESS` | `200 OK` / `201 Created` | Yêu cầu được thực thi thành công. |
| `1001` | `VALIDATION_ERROR` | `400 Bad Request` | Dữ liệu đầu vào thiếu trường bắt buộc hoặc sai định dạng/ràng buộc `@Valid`. |
| `1002` | `UNAUTHENTICATED` | `401 Unauthorized` | Thiếu JWT Token, Token sai chữ ký, đã hết hạn hoặc đã nằm trong danh sách thu hồi (Blacklist). |
| `1003` | `ACCESS_DENIED` | `403 Forbidden` | Người dùng đã đăng nhập nhưng không có Permission yêu cầu hoặc truy cập trái phép tài nguyên của người khác. |
| `1004` | `RESOURCE_NOT_FOUND` | `404 Not Found` | Không tìm thấy bản ghi theo định danh hoặc bản ghi đã bị xóa mềm / chưa công khai. |
| `1005` | `DUPLICATE_RESOURCE` | `409 Conflict` | Dữ liệu vi phạm ràng buộc duy nhất (trùng Email, mã hãng, mã sân bay, mã hạng vé, số hiệu chuyến bay...). |
| `1006` | `BUSINESS_RULE_VIOLATION` | `422 Unprocessable Entity` / `400` | Thao tác vi phạm quy tắc nghiệp vụ (ghế đã có người giữ, xóa loại ghế đang dùng, mở bán chuyến chưa có giá...). |
| `1007` | `INVALID_CREDENTIALS` | `401 Unauthorized` | Sai địa chỉ Email hoặc Mật khẩu khi đăng nhập / đổi mật khẩu. |
| `1008` | `ACCOUNT_INACTIVE` | `403 Forbidden` | Tài khoản người dùng đang bị khóa (`is_active = false`). |
| `9999` | `INTERNAL_ERROR` | `500 Internal Server Error` | Lỗi hệ thống hoặc lỗi kết nối dịch vụ hạ tầng ngoài dự kiến. |

---

## 2. Đặc tả Chi tiết Hệ thống Endpoint Theo Phân hệ

### 2.1 Phân hệ Authentication & Account (`AuthController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/auth/register` | `POST` | Đăng ký tài khoản `CUSTOMER` mới và cấp ngay cặp Access/Refresh Token (`LoginResponse`) để vào thẳng trang chủ | Public (`REGISTER`) |
| `/api/auth/login` | `POST` | Đăng nhập, cấp cặp Access Token & Refresh Token | Public (`LOGIN`) |
| `/api/auth/google` | `POST` | Đăng nhập hoặc tự động đăng ký bằng Google ID Token (`{ id_token }`), trả `LoginResponse` | Public (`GOOGLE_AUTH`) |
| `/api/auth/logout` | `POST` | Đăng xuất, thu hồi Access Token & xóa Refresh Token | `LOGOUT` |
| `/api/auth/refresh` | `POST` | Làm mới cặp Access/Refresh Token (Token Rotation) | Public (kiểm tra Refresh Token Whitelist) |
| `/api/auth/password-reset/request` | `POST` | Yêu cầu đặt lại mật khẩu qua Email | Public (`PASSWORD_RESET`) |
| `/api/auth/password-reset/confirm` | `POST` | Xác nhận đặt lại mật khẩu mới bằng Reset Token | Public (`PASSWORD_RESET`) |
| `/api/auth/change-password` | `POST` | Đổi mật khẩu của tài khoản đang đăng nhập | `PASSWORD_CHANGE_SELF` |

---

### 2.2 Phân hệ Hồ sơ Cá nhân (`ProfileController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/profile` | `GET` | Xem thông tin hồ sơ cá nhân của chính mình | `PROFILE_READ_SELF` |
| `/api/profile` | `PUT` | Cập nhật thông tin hồ sơ cá nhân (Họ tên, Điện thoại) | `PROFILE_UPDATE_SELF` |
| `/api/profile/avatar` | `POST` | Tải ảnh đại diện (`MultipartFile`) lên Cloudinary | `PROFILE_UPDATE_SELF` |

---

### 2.3 Phân hệ Quản lý Người dùng (`UserController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/users` | `GET` | Danh sách người dùng (phân trang, tìm kiếm, lọc `role`, `status`) | `USER_READ` |
| `/api/admin/users/{id}` | `GET` | Xem chi tiết thông tin một người dùng | `USER_READ_DETAIL` |
| `/api/admin/users` | `POST` | Tạo tài khoản người dùng mới và chỉ định Role | `USER_CREATE` |
| `/api/admin/users/{id}` | `PUT` | Cập nhật thông tin, thay đổi Role, bật/tắt trạng thái `is_active` | `USER_UPDATE` |
| `/api/admin/users/{id}` | `DELETE` | Xóa mềm người dùng (chặn xóa tài khoản có Role `ADMIN`) | `USER_DELETE` |
| `/api/admin/users/{id}/reset-password` | `POST` | Đặt lại mật khẩu cho người dùng, trả về mật khẩu tạm thời | `USER_UPDATE` |

---

### 2.4 Phân hệ Phân quyền RBAC (`RbacController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/roles` | `GET` | Xem danh mục 3 vai trò cố định (`ADMIN`, `STAFF`, `CUSTOMER`) | `ROLE_READ` |
| `/api/admin/permissions` | `GET` | Xem danh mục quyền hạn (lọc theo `module`, tìm theo `keyword`) | `ROLE_READ` |

---

### 2.5 Phân hệ Danh mục Hạ tầng Bay Công khai & Quản trị (`airlines` · `cities` · `airports`)

> Ký hiệu `{resource}` đại diện cho `airlines`, `cities`, `airports`; tiền tố quyền `*` tương ứng là `AIRLINE`, `CITY`, `AIRPORT`.

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/public/{resource}` | `GET` | Danh sách công khai cho khách hàng (chỉ bản ghi `ACTIVE`) | Public |
| `/api/public/{resource}/{id}` | `GET` | Xem chi tiết một bản ghi công khai | Public |
| `/api/admin/{resource}` | `GET` | Danh sách quản trị (xem cả bản ghi `INACTIVE`, lọc & phân trang) | `*_READ` |
| `/api/admin/{resource}/{id}` | `GET` | Xem chi tiết một bản ghi trong khu vực quản trị | `*_READ_DETAIL` |
| `/api/admin/{resource}` | `POST` | Tạo mới bản ghi danh mục | `*_CREATE` |
| `/api/admin/{resource}/{id}` | `PUT` | Cập nhật thông tin bản ghi danh mục | `*_UPDATE` |
| `/api/admin/{resource}/{id}/active` | `PUT` | Bật hoặc tắt trạng thái hoạt động (`is_active`) | `*_UPDATE` |
| `/api/admin/{resource}/{id}` | `DELETE` | Xóa mềm bản ghi danh mục | `*_DELETE` |

---

### 2.6 Phân hệ Tàu bay, Loại ghế & Sơ đồ Ghế (`AircraftController` · `SeatTypeController` · `SeatMapController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/aircrafts` | `GET` | Danh sách tàu bay (phân trang, tìm kiếm) | `AIRCRAFT_READ` |
| `/api/admin/aircrafts/{id}` | `GET` | Chi tiết thông số một tàu bay | `AIRCRAFT_READ_DETAIL` |
| `/api/admin/aircrafts` | `POST` | Tạo tàu bay mới | `AIRCRAFT_CREATE` |
| `/api/admin/aircrafts/{id}` | `PUT` | Cập nhật thông số tàu bay | `AIRCRAFT_UPDATE` |
| `/api/admin/aircrafts/{id}/active` | `PUT` | Bật/tắt trạng thái hoạt động tàu bay | `AIRCRAFT_UPDATE` |
| `/api/admin/aircrafts/{id}` | `DELETE` | Xóa mềm tàu bay | `AIRCRAFT_DELETE` |
| `/api/admin/seat-types` | `GET` | Danh sách loại ghế (`seat_class`, `surcharge`, `color_hex`) | `SEAT_CONFIG_READ` |
| `/api/admin/seat-types/{id}` | `GET` | Chi tiết một loại ghế | `SEAT_CONFIG_READ_DETAIL` |
| `/api/admin/seat-types` | `POST` | Tạo loại ghế mới | `SEAT_CONFIG_CREATE` |
| `/api/admin/seat-types/{id}` | `PUT` | Cập nhật thông tin loại ghế | `SEAT_CONFIG_UPDATE` |
| `/api/admin/seat-types/{id}/active` | `PUT` | Bật/tắt trạng thái loại ghế | `SEAT_CONFIG_UPDATE` |
| `/api/admin/seat-types/{id}` | `DELETE` | Xóa mềm loại ghế (chặn nếu đang dùng trong `aircraft_seats`) | `SEAT_CONFIG_DELETE` |
| `/api/admin/aircrafts/{id}/seat-map` | `GET` | Xem sơ đồ ghế vật lý của một tàu bay | `SEAT_CONFIG_READ_DETAIL` |
| `/api/admin/aircrafts/{id}/seat-map` | `PUT` | Lưu thay thế toàn bộ sơ đồ ghế tàu bay trong 1 Transaction | `SEAT_CONFIG_UPDATE` |

---

### 2.7 Phân hệ Khuyến mãi (`PromotionController` · `PromotionPublicController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/public/promotions` | `GET` | Danh sách khuyến mãi đang hiệu lực hiển thị cho khách | Public |
| `/api/public/promotions/{id}` | `GET` | Xem chi tiết một chương trình khuyến mãi (khách xem) | Public |
| `/api/admin/promotions` | `GET` | Danh sách khuyến mãi quản trị (lọc `is_active`, `discount_type`, `trip_type`) | `PROMOTION_READ` |
| `/api/admin/promotions/{id}` | `GET` | Chi tiết khuyến mãi kèm danh sách `scopes` và `excluded_flights` | `PROMOTION_READ_DETAIL` |
| `/api/admin/promotions` | `POST` | Tạo chương trình khuyến mãi mới (kèm phạm vi và loại trừ) | `PROMOTION_CREATE` |
| `/api/admin/promotions/{id}` | `PUT` | Cập nhật chương trình khuyến mãi (kèm phạm vi và loại trừ) | `PROMOTION_UPDATE` |
| `/api/admin/promotions/{id}/active` | `PUT` | Bật/tắt trạng thái khuyến mãi | `PROMOTION_UPDATE` |
| `/api/admin/promotions/{id}` | `DELETE` | Xóa mềm chương trình khuyến mãi | `PROMOTION_DELETE` |

---

### 2.8 Phân hệ Voucher & Ví Voucher (`VoucherController` · `VoucherCustomerController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/vouchers` | `GET` | Danh sách định nghĩa Voucher (quản trị) | `VOUCHER_READ` |
| `/api/admin/vouchers/{id}` | `GET` | Chi tiết định nghĩa Voucher kèm `scopes` và `excluded_flights` | `VOUCHER_READ_DETAIL` |
| `/api/admin/vouchers` | `POST` | Tạo định nghĩa Voucher mới (`GLOBAL` hoặc `ASSIGNED`) | `VOUCHER_CREATE` |
| `/api/admin/vouchers/{id}` | `PUT` | Cập nhật định nghĩa Voucher | `VOUCHER_UPDATE` |
| `/api/admin/vouchers/{id}/active` | `PUT` | Bật/tắt trạng thái định nghĩa Voucher | `VOUCHER_UPDATE` |
| `/api/admin/vouchers/{id}` | `DELETE` | Xóa mềm định nghĩa Voucher | `VOUCHER_DELETE` |
| `/api/admin/vouchers/{id}/assign` | `POST` | Phát tặng Voucher (`ASSIGNED`) cho danh sách khách hàng | `VOUCHER_UPDATE` |
| `/api/voucher-store` | `GET` | Xem Kho Voucher `GLOBAL` đang mở phát hành | `VOUCHER_CLAIM` |
| `/api/vouchers/{id}/claim` | `POST` | Khách hàng nhận Voucher `GLOBAL` vào Ví cá nhân | `VOUCHER_CLAIM` |
| `/api/my-vouchers` | `GET` | Danh sách Voucher trong Ví cá nhân của tôi | `VOUCHER_READ` (Self) |
| `/api/my-vouchers/{id}` | `GET` | Xem chi tiết một Voucher trong Ví cá nhân của tôi | `VOUCHER_READ_DETAIL` (Self) |

---

### 2.9 Phân hệ Tin tức & Chuyên mục (`NewsController` · `NewsCategoryController` & Public Controllers)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/public/news` | `GET` | Danh sách bài viết đã xuất bản (`PUBLISHED`) cho khách | Public |
| `/api/public/news/{id}` | `GET` | Xem chi tiết bài viết đã xuất bản (bài chưa đăng trả lỗi `1004`) | Public |
| `/api/public/news-categories` | `GET` | Danh sách chuyên mục tin tức đang hoạt động cho khách | Public |
| `/api/admin/news` | `GET` | Danh sách bài viết quản trị (xem cả `DRAFT`, `UNPUBLISHED`) | `NEWS_READ` |
| `/api/admin/news/{id}` | `GET` | Xem chi tiết bài viết (quản trị) | `NEWS_READ_DETAIL` |
| `/api/admin/news` | `POST` | Tạo bài viết mới (trạng thái khởi tạo `DRAFT`, lọc HTML bằng `jsoup`) | `NEWS_CREATE` |
| `/api/admin/news/{id}` | `PUT` | Cập nhật nội dung bài viết và danh sách chuyên mục | `NEWS_UPDATE` |
| `/api/admin/news/{id}` | `DELETE` | Xóa mềm bài viết | `NEWS_DELETE` |
| `/api/admin/news/{id}/publish` | `POST` | Xuất bản bài viết (`PUBLISHED`, yêu cầu ≥ 1 chuyên mục) | `NEWS_PUBLISH` |
| `/api/admin/news/{id}/unpublish` | `POST` | Ngừng hiển thị bài viết (`UNPUBLISHED`) | `NEWS_UNPUBLISH` |
| `/api/admin/news-categories` | `GET` | Danh sách chuyên mục tin tức (quản trị) | `NEWS_CATEGORY_READ` |
| `/api/admin/news-categories/{id}` | `GET` | Chi tiết một chuyên mục tin tức | `NEWS_CATEGORY_READ_DETAIL` |
| `/api/admin/news-categories` | `POST` | Tạo chuyên mục tin tức mới | `NEWS_CATEGORY_CREATE` |
| `/api/admin/news-categories/{id}` | `PUT` | Cập nhật chuyên mục tin tức | `NEWS_CATEGORY_UPDATE` |
| `/api/admin/news-categories/{id}/active` | `PUT` | Bật/tắt trạng thái chuyên mục tin tức | `NEWS_CATEGORY_UPDATE` |
| `/api/admin/news-categories/{id}` | `DELETE` | Xóa mềm chuyên mục (chặn nếu còn bài viết gắn với chuyên mục) | `NEWS_CATEGORY_DELETE` |

---

### 2.10 Phân hệ Tải ảnh Quản trị & Thao tác Hàng loạt (`AdminUploadController` & `BaseCrudController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/uploads/image` | `POST` | Tải ảnh dùng chung cho khu vực quản trị lên Cloudinary | `ADMIN` / `STAFF` |
| `/api/admin/{resource}/bulk` | `PATCH` | Bật/tắt trạng thái `is_active` hàng loạt (tối đa 100 ID) | `*_UPDATE` |
| `/api/admin/{resource}/bulk` | `DELETE` | Xóa mềm hàng loạt bản ghi danh mục (tối đa 100 ID) | `*_DELETE` |

---

### 2.11 Phân hệ Chuyến bay, Hạng vé, Quy định, Giá vé & Tồn ghế (Phase 2 Controllers)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/public/flights/search` | `GET` | Tìm kiếm chuyến bay theo tuyến, ngày bay, số lượng hành khách | Public (`FLIGHT_SEARCH`) |
| `/api/public/flights` | `GET` | Danh sách chuyến bay đang mở bán (`OPEN`) cho khách | Public |
| `/api/public/flights/{id}` | `GET` | Chi tiết chuyến bay kèm bảng giá hạng vé & khuyến mãi | Public |
| `/api/public/flights/{id}/seat-map` | `GET` | Xem sơ đồ ghế công khai của chuyến bay | Public |
| `/api/public/baggage-options` | `GET` | Danh sách gói hành lý đang hoạt động (lọc theo `airline_id`) | Public |
| `/api/public/fare-rules` | `GET` | Danh sách quy định hoàn vé hiệu lực mới nhất của các hạng vé | Public |
| `/api/admin/flights` | `GET` | Danh sách chuyến bay quản trị (hỗ trợ 7 bộ lọc tìm kiếm) | `FLIGHT_READ` |
| `/api/admin/flights/{id}` | `GET` | Chi tiết chuyến bay quản trị (kèm danh sách hành khách đặt chỗ) | `FLIGHT_DETAIL_READ` |
| `/api/admin/flights` | `POST` | Tạo chuyến bay mới (hỗ trợ chuyến bổ sung qua `parent_flight_id`) | `FLIGHT_CREATE` |
| `/api/admin/flights/{id}` | `PUT` | Cập nhật thông tin lịch bay & trạng thái vận hành | `FLIGHT_UPDATE` |
| `/api/admin/flights/{id}/activate` | `POST` | Mở bán chuyến bay (`sales_status = OPEN`) | `FLIGHT_ACTIVATE` |
| `/api/admin/flights/{id}/deactivate` | `POST` | Đóng bán chuyến bay (`sales_status = CLOSED`) | `FLIGHT_DEACTIVATE` |
| `/api/admin/flights/{id}` | `DELETE` | Xóa mềm chuyến bay chưa có đặt chỗ | `FLIGHT_DEACTIVATE` |
| `/api/admin/fare-classes` | `GET / POST` | Danh sách & Tạo mới hạng vé (`FareClass`) | `FARE_CLASS_READ` / `CREATE` |
| `/api/admin/fare-classes/{id}` | `GET / PUT / DELETE` | Chi tiết, Cập nhật, Bật/tắt (`/active`), Xóa mềm & Bulk hạng vé | `FARE_CLASS_*` |
| `/api/admin/fare-rules` | `GET / POST` | Danh sách & Tạo phiên bản quy định hoàn vé mới (`FareRule`) | `FARE_RULE_READ` / `CREATE` |
| `/api/admin/fare-rules/{id}` | `GET / PUT / DELETE` | Chi tiết, Cập nhật, Bật/tắt (`/active`), Xóa mềm & Bulk quy định vé | `FARE_RULE_*` |
| `/api/admin/baggage-options` | `GET / POST` | Danh sách & Tạo mới gói hành lý ký gửi (`BaggageOption`) | `BAGGAGE_READ` / `CREATE` |
| `/api/admin/baggage-options/{id}` | `GET / PUT / DELETE` | Chi tiết, Cập nhật, Bật/tắt (`/active`), Xóa mềm & Bulk gói hành lý | `BAGGAGE_*` |
| `/api/admin/flight-fares` | `GET / POST` | Danh sách & Tạo cấu hình giá người lớn theo chuyến (`FlightFare`) | `FLIGHT_FARE_READ` / `CREATE` |
| `/api/admin/flight-fares/{id}` | `GET / PUT / DELETE` | Chi tiết, Cập nhật & Xóa cấu hình giá chuyến bay | `FLIGHT_FARE_*` |
| `/api/admin/flights/{flightId}/seat-map` | `GET` | Xem sơ đồ ghế và thống kê tồn ghế của chuyến bay (quản trị) | `SEAT_INVENTORY_READ_DETAIL` |
| `/api/admin/flights/{flightId}/seat-inventory` | `PUT` | Khởi tạo hoặc cập nhật tồn ghế chuyến bay từ sơ đồ tàu bay | `SEAT_INVENTORY_MANAGE` |
| `/api/admin/flight-seats/{id}/block` | `POST` | Khóa một ghế trên chuyến bay (`AVAILABLE → BLOCKED`) | `SEAT_INVENTORY_MANAGE` |
| `/api/admin/flight-seats/{id}/unblock` | `POST` | Mở khóa một ghế trên chuyến bay (`BLOCKED → AVAILABLE`) | `SEAT_INVENTORY_MANAGE` |

---

### 2.12 Phân hệ Đặt vé & Giữ ghế (`BookingController` · `BookingPublicController` · `AdminBookingController` · `SeatHoldController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/public/bookings/lookup` | `GET` | Tra cứu đặt chỗ công khai bằng `booking_code` + `email` | Public |
| `/api/bookings` | `POST` | Tạo/ghi đè bản nháp `DRAFT` ở bước hành khách (mỗi khách tối đa 1 bản nháp, chưa giữ ghế) | `BOOKING_CREATE` |
| `/api/bookings` | `GET` | Danh sách các đơn đặt vé của chính tôi (mặc định ẩn `DRAFT`) | `BOOKING_READ_SELF` |
| `/api/bookings/{id}` | `GET` | Xem chi tiết một đơn đặt vé của chính tôi | `BOOKING_READ_SELF` |
| `/api/bookings/{id}/cancel` | `POST` | Hủy đơn đặt vé của chính tôi (giải phóng ghế, voucher, vé) | `BOOKING_CANCEL_SELF` |
| `/api/bookings/{id}/checkout` | `POST` | Xác nhận giữ chỗ: `DRAFT → PENDING_PAYMENT`, bắt đầu đồng hồ 15 phút (idempotent) | `BOOKING_CREATE` |
| `/api/bookings/{id}/passengers` | `POST` | Thêm hoặc cập nhật danh sách hành khách cho Booking | `PASSENGER_CREATE` |
| `/api/bookings/{id}/seats/hold` | `POST` | Chọn và giữ ghế tạm thời 15 phút (khóa chống trùng 3 lớp) | `BOOKING_CREATE` |
| `/api/bookings/{bookingId}/seats/hold/{seatHoldId}` | `DELETE` | Nhả ghế đang giữ tạm thời trong đơn đặt vé | `BOOKING_CREATE` |
| `/api/bookings/{id}/baggages` | `POST` | Chọn hoặc cập nhật gói hành lý mua thêm cho Booking | `BOOKING_CREATE` |
| `/api/bookings/{id}/voucher` | `POST` | Áp dụng một Voucher từ Ví cá nhân vào Booking | `VOUCHER_APPLY` |
| `/api/bookings/{id}/voucher` | `DELETE` | Gỡ Voucher đã áp dụng khỏi Booking | `VOUCHER_APPLY` |
| `/api/admin/bookings` | `GET` | Danh sách đơn đặt vé toàn hệ thống (quản trị) | `BOOKING_READ` |
| `/api/admin/bookings/{id}` | `GET` | Xem chi tiết một đơn đặt vé (quản trị) | `BOOKING_READ` |
| `/api/admin/bookings/{id}/cancel` | `POST` | Hủy đơn đặt vé từ màn hình quản trị | `BOOKING_READ` |

---

### 2.13 Phân hệ Thanh toán & Vé điện tử (`PaymentController` · `ETicketController` · `ETicketPublicController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/bookings/{id}/payments` | `POST` | Khởi tạo giao dịch thanh toán (`VNPAY`, `PAYOS`, `VIETQR`, `BANK_TRANSFER`) | `PAYMENT_CREATE` |
| `/api/payments/{paymentId}` | `GET` | Xem chi tiết một giao dịch thanh toán | `PAYMENT_READ_SELF` / `BOOKING_READ` |
| `/api/payments/callback` | `POST` | Nhận kết quả thanh toán từ Mock Gateway (chống trùng Idempotent) | Public (Xác thực payload) |
| `/api/payments/vnpay/return` | `GET` | VNPay Return URL — xác minh chữ ký và chuyển hướng về Frontend | Public (HMAC-SHA512) |
| `/api/payments/vnpay/ipn` | `GET / POST` | VNPay IPN Server-to-Server xác nhận giao dịch | Public (HMAC-SHA512) |
| `/api/payments/payos/return` | `GET` | payOS Return URL — đồng bộ trạng thái và chuyển hướng về Frontend | Public |
| `/api/payments/payos/cancel` | `GET` | payOS Cancel URL — đánh dấu hủy lượt thanh toán và chuyển hướng | Public |
| `/api/payments/payos/webhook` | `POST` | payOS Webhook Server-to-Server xác nhận thanh toán VietQR | Public (HMAC-SHA256) |
| `/api/payments/{paymentId}/payos/sync` | `POST` | Đồng bộ chủ động trạng thái thanh toán từ máy chủ payOS | `PAYMENT_READ_SELF` / `BOOKING_READ` |
| `/api/bookings/{bookingId}/e-tickets` | `GET` | Danh sách vé điện tử đã phát hành của một đơn đặt vé | `ETICKET_READ_SELF` / `BOOKING_READ` |
| `/api/public/e-tickets/verify` | `GET` | Xác thực vé điện tử công khai qua mã QR (`ticket_code`, ẩn PII) | Public |

---

### 2.14 Phân hệ Dashboard Thống kê & Thông báo (`DashboardController` · `NotificationController`)

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/admin/dashboard/operational` | `GET` | Dashboard vận hành chuyến bay & ghế trống cho `STAFF` / `ADMIN` | `DASHBOARD_READ_OPERATIONAL` |
| `/api/admin/dashboard` | `GET` | Dashboard tổng quan & báo cáo doanh thu dành riêng cho `ADMIN` | `DASHBOARD_READ` |
| `/api/notifications` | `GET` | Danh sách thông báo In-app của chính tôi (lọc `unread`) | `NOTIFICATION_READ_SELF` |
| `/api/notifications/unread-count` | `GET` | Đếm số lượng thông báo chưa đọc (Frontend Polling 60 giây) | `NOTIFICATION_READ_SELF` |
| `/api/notifications/{id}/read` | `PATCH` | Đánh dấu một thông báo của tôi là đã đọc | `NOTIFICATION_READ_SELF` |
| `/api/notifications/read-all` | `PATCH` | Đánh dấu tất cả thông báo của tôi là đã đọc | `NOTIFICATION_READ_SELF` |

---

### 2.15 Phân hệ Hỗ trợ Trực tuyến Thời gian thực (`ChatController` · `ChatWebSocketController`)

#### 2.15.1 REST API (`/api/chat/**`) — Bọc trong `ApiResponse<T>` & `PageData<T>`

| Endpoint | HTTP Method | Tên Chức năng API | Quyền hạn (Auth / Permission) |
| :--- | :---: | :--- | :--- |
| `/api/chat/conversations` | `POST` | Khách lấy hội thoại đang mở (`WAITING`/`OPEN`) hoặc tạo mới kèm Hybrid Auto-Routing | `CHAT_SELF` |
| `/api/chat/conversations/me` | `GET` | Khách xem lịch sử các cuộc hội thoại của chính mình (phân trang `PageData`) | `CHAT_SELF` |
| `/api/chat/conversations` | `GET` | Staff/Admin xem danh sách hội thoại theo `tab` (`WAITING` \| `MINE` \| `ALL` \| `CLOSED`), `keyword` | `CHAT_SUPPORT_READ` |
| `/api/chat/conversations/{id}` | `GET` | Xem chi tiết hội thoại (thông tin khách + đơn vé ngữ cảnh, kiểm tra chủ sở hữu chống IDOR) | `CHAT_SELF` / `CHAT_SUPPORT_READ` |
| `/api/chat/conversations/{id}/messages` | `GET` | Tải lịch sử tin nhắn (phân trang hoặc `after_id` để đồng bộ tin bị lỡ sau reconnect) | `CHAT_SELF` / `CHAT_SUPPORT_READ` |
| `/api/chat/conversations/{id}/messages` | `POST` | Gửi tin nhắn qua REST fallback (hỗ trợ `reply_to_message_id`, lọc XSS `jsoup`) | `CHAT_SELF` / `CHAT_SUPPORT_REPLY` |
| `/api/chat/conversations/{id}/assign` | `POST` | Staff/Admin tiếp nhận hội thoại `WAITING` (Atomic Conditional SQL Update, `409` nếu đã có người nhận) | `CHAT_SUPPORT_REPLY` |
| `/api/chat/conversations/{id}/release` | `POST` | Trả hội thoại `OPEN` về hàng chờ chung `WAITING` (`assigned_staff_id = NULL`) | `CHAT_SUPPORT_REPLY` |
| `/api/chat/conversations/{id}/reassign` | `POST` | Admin chuyển tiếp/chuyển giao hội thoại cho `target_staff_id` & phát thông báo `CHAT_CONVERSATION_ASSIGNED` | `CHAT_SUPPORT_REASSIGN` |
| `/api/chat/conversations/{id}/close` | `POST` | Đóng hội thoại (`CLOSED`) và phát sự kiện realtime `CONVERSATION_CLOSED` | `CHAT_SUPPORT_REPLY` |
| `/api/chat/conversations/{id}/read` | `POST` | Đánh dấu đã đọc tin nhắn phía đối diện, reset bộ đếm `unread_*_count` | `CHAT_SELF` / `CHAT_SUPPORT_READ` |
| `/api/chat/unread-count` | `GET` | Đếm tổng số tin nhắn chat chưa đọc của người dùng hiện tại | `CHAT_SELF` / `CHAT_SUPPORT_READ` |
| `/api/chat/attachments` | `POST` | Tải ảnh đính kèm (`multipart/form-data`) lên Cloudinary, trả về `attachment_url` | `CHAT_SELF` / `CHAT_SUPPORT_REPLY` |
| `/api/chat/agents` | `GET` | Admin lấy danh sách `STAFF`/`ADMIN` hoạt động kèm trạng thái online & số hội thoại `OPEN` | `CHAT_SUPPORT_REASSIGN` |
| `/api/chat/presence` | `GET` | Lấy trạng thái trực tuyến hiện tại của đội hỗ trợ (`online_staff_count`, `is_support_online`) | Đã đăng nhập (`isAuthenticated`) |

#### 2.15.2 WebSocket STOMP Protocol (`/ws`)
- **Handshake & Proxy:** Endpoint native WebSocket `/ws` (không dùng SockJS), `SecurityConfig` cho phép `/ws` và `/ws/**`, `WebSocketConfig` cấu hình `setAllowedOriginPatterns` từ `app.cors.allowed-origins` và dùng chung `JsonMapper` (`SNAKE_CASE`). Qua Nginx Reverse Proxy (`location ^~ /ws`) với `proxy_http_version 1.1`, `Upgrade $http_upgrade`, `Connection "upgrade"`, `proxy_buffering off`.
- **Xác thực & Chống IDOR (`WebSocketAuthChannelInterceptor`):**
  - Frame `CONNECT`: đọc header `Authorization: Bearer <access_token>` → xác thực JWT + Redis Blacklist (`InvalidatedToken`) + nạp `CachedAuthorities`.
  - Frame `SUBSCRIBE`: `/topic/chat/queue` bắt buộc `CHAT_SUPPORT_READ`; `/topic/chat/conversations/{id}` bắt buộc là chủ hội thoại hoặc `CHAT_SUPPORT_READ`.
- **Client → Server (`@MessageMapping`):** `/app/chat.send` (hỗ trợ `reply_to_message_id`), `/app/chat.typing`, `/app/chat.read`.
- **Server → Client (Broker Topics):**
  - `/topic/chat/conversations/{id}`: `MESSAGE_NEW`, `TYPING`, `READ_RECEIPT`.
  - `/topic/chat/queue` (`STAFF`/`ADMIN`): `CONVERSATION_CREATED`, `MESSAGE_NEW`, `CONVERSATION_ASSIGNED`, `CONVERSATION_RELEASED`, `CONVERSATION_CLOSED`, `CONVERSATION_UPDATED`.
  - `/topic/chat/presence`: `online_staff_count`, `is_support_online`.

#### 2.15.3 Kích hoạt Thông báo In-app cho 4 Luồng Chat (`V29__add_chat_notification_types.sql`)
| Luồng Sự kiện | `NotificationType` | Người nhận (Chống tự gửi & khử trùng) | `title` / `link_url` / `dedupe_key` |
| :--- | :--- | :--- | :--- |
| **1. Khách hàng gửi tin nhắn** | `CHAT_MESSAGE` | `assignedStaff` + các `ADMIN` hoạt động (nếu đã gán) hoặc toàn bộ `STAFF` + `ADMIN` hoạt động (nếu `WAITING`) | `title`: `"Tin nhắn mới từ <customerName>"`<br>`link_url`: `"/admin/support-chat?conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **2. `ADMIN` trả lời khách** | `CHAT_MESSAGE` | `CUSTOMER` chủ hội thoại | `title`: `"Quản trị viên <adminName> đã trả lời tin nhắn"`<br>`link_url`: `"/?openChat=1&conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **3. `STAFF` trả lời khách** | `CHAT_MESSAGE` | `CUSTOMER` chủ hội thoại | `title`: `"Nhân viên hỗ trợ <staffName> đã trả lời tin nhắn"`<br>`link_url`: `"/?openChat=1&conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **4. `ADMIN` chuyển tiếp cho `STAFF`** | `CHAT_CONVERSATION_ASSIGNED` | `targetStaff` được chỉ định | `title`: `"Bạn được chuyển tiếp cuộc hội thoại hỗ trợ"`<br>`body`: `"<adminName> đã chuyển tiếp hội thoại của khách hàng <customerName> cho bạn."`<br>`link_url`: `"/admin/support-chat?conversationId=<id>"`<br>`dedupe_key`: `"chat:reassign:<conversationId>:msg:<noticeMessageId>"` |
