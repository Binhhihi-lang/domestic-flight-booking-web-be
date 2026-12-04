# ĐẶC TẢ YÊU CẦU HỆ THỐNG (FUNCTIONAL & NON-FUNCTIONAL REQUIREMENTS)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phương pháp luận:** Phân tích & Thiết kế Hệ thống hướng đối tượng (Design-First Engineering)  
**Phạm vi:** Toàn hệ thống (Phase 1: Nền tảng & Dữ liệu nền · Phase 2: Chuyến bay, Giá vé & Tồn ghế · Phase 3: Đặt vé, Giữ ghế, Thanh toán, Vé điện tử & Thống kê)

---

## 1. Giới thiệu & Phạm vi Hệ thống

### 1.1 Mục tiêu Hệ thống
Hệ thống **Website Đặt Vé Máy Bay Nội Địa (VinaFly)** được thiết kế nhằm số hóa toàn trình quy trình phân phối, tìm kiếm, định giá, giữ chỗ, thanh toán và phát hành vé máy bay nội địa bay thẳng tại Việt Nam. Hệ thống phục vụ hai nhóm mục tiêu chính:
1. **Đối với Khách hàng (Guest & Customer):** Cung cấp kênh tra cứu chuyến bay nhanh chóng, minh bạch về giá vé trọn gói và quy định hoàn vé, cho phép chọn ghế trực quan trên sơ đồ tàu bay, áp dụng khuyến mãi/voucher từ ví cá nhân, thanh toán trực tuyến an toàn và nhận vé điện tử tức thời.
2. **Đối với Đội ngũ Vận hành & Quản trị (Staff & Admin):** Cung cấp nền tảng quản trị tập trung để quản lý danh mục hạ tầng hàng không (hãng bay, thành phố, sân bay, tàu bay, loại ghế, sơ đồ ghế), thiết lập lịch bay, điều hành trạng thái chuyến bay, cấu hình biểu giá linh hoạt theo thời gian, giám sát tồn ghế và theo dõi báo cáo thống kê doanh thu.

### 1.2 Phân loại Tác nhân (System Actors)

| Mã Actor | Tên Tác nhân | Phân loại | Mô tả Vai trò & Phạm vi Truy cập |
| :--- | :--- | :--- | :--- |
| `ACT-01` | **GUEST** (Khách vãng lai) | Người dùng cuối chưa xác thực | Truy cập phân khu công khai (`/api/public/**`): tìm kiếm chuyến bay, xem sơ đồ ghế/quy định vé/hành lý, xem danh mục hãng bay/thành phố/sân bay, xem tin tức/khuyến mãi, tra cứu đặt chỗ công khai, xác thực vé điện tử qua QR, đăng ký và đăng nhập. |
| `ACT-02` | **CUSTOMER** (Khách hàng) | Người dùng cuối đã xác thực | Kế thừa quyền tra cứu của GUEST và sử dụng các chức năng cá nhân: quản lý hồ sơ, nhận/xem ví voucher, tạo đơn đặt vé, chọn & giữ ghế 15 phút, mua thêm hành lý, áp voucher, thanh toán trực tuyến, xem/hủy đơn đặt vé của mình, xem vé điện tử, **trò chuyện hỗ trợ trực tuyến thời gian thực** và nhận thông báo. |
| `ACT-03` | **STAFF** (Nhân viên vận hành) | Người dùng nội bộ | Truy cập khu vực quản trị vận hành: quản lý lịch bay, chuyển trạng thái vận hành/mở bán chuyến bay, cấu hình giá chuyến bay, quản lý và khóa/mở khóa tồn ghế chuyến bay, tra cứu danh sách đặt chỗ, xem Dashboard vận hành và **tiếp nhận/trả lời/đóng hội thoại hỗ trợ khách hàng trực tuyến** (không truy cập quản lý người dùng, RBAC và doanh thu tài chính). |
| `ACT-04` | **ADMIN** (Quản trị viên) | Người dùng nội bộ cấp cao | Toàn quyền quản trị hệ thống: quản lý người dùng, tra cứu RBAC, quản trị toàn bộ danh mục nền (Airline, City, Airport, Aircraft, SeatType, SeatMap, FareClass, FareRule, BaggageOption), quản lý Promotion/Voucher/News, điều hành chuyến bay/đặt chỗ, **giám sát hộp thư hỗ trợ và chuyển tiếp/chuyển giao hội thoại cho nhân viên** và xem Dashboard tổng quan doanh thu. |
| `ACT-05` | **PAYMENT GATEWAY** | Hệ thống ngoài | Cổng thanh toán trực tuyến (VNPay, payOS VietQR, Mock Gateway) tiếp nhận yêu cầu thanh toán và gửi thông báo kết quả giao dịch (IPN / Webhook / Callback) về hệ thống. |

---

## 2. Đặc tả Yêu cầu Chức năng (Functional Requirements — FR)

### 2.1 Phân hệ 1: Xác thực, Tài khoản & Phân quyền (Authentication, User & RBAC)

| Mã FR | Tên Yêu cầu | Mô tả Chi tiết Yêu cầu Thiết kế | Actor | Mức ưu tiên |Mã UC liên kết |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `FR-AUTH-01` | Đăng ký tài khoản khách hàng | Hệ thống cho phép GUEST đăng ký tài khoản mới với Email duy nhất, Mật khẩu (tối thiểu 8 ký tự), Họ tên và Số điện thoại; tài khoản mới mặc định mang vai trò `CUSTOMER`. | GUEST | Bắt buộc | `AUTH-01` |
| `FR-AUTH-02` | Đăng nhập & Cấp phát cặp Token | Hệ thống xác thực Email/Mật khẩu, kiểm tra trạng thái `is_active = true` và cấp cặp JWT Access Token (ngắn hạn) cùng Refresh Token (lưu Whitelist trên Redis). | Mọi User | Bắt buộc | `AUTH-02` |
| `FR-AUTH-03` | Đăng xuất & Thu hồi Token | Hệ thống cho phép người dùng đăng xuất, đưa Access Token hiện tại vào danh sách thu hồi (Redis Blacklist) và xóa Refresh Token khỏi Whitelist. | CUSTOMER, STAFF, ADMIN | Bắt buộc | `AUTH-03` |
| `FR-AUTH-04` | Làm mới phiên đăng nhập (Refresh Token Rotation) | Hệ thống cho phép cấp cặp Access/Refresh Token mới từ Refresh Token hợp lệ và thu hồi ngay Refresh Token cũ để chống đánh cắp phiên. | CUSTOMER, STAFF, ADMIN | Bắt buộc | `AUTH-06` |
| `FR-AUTH-05` | Khôi phục mật khẩu | Hệ thống cho phép yêu cầu mã Reset Token có thời hạn gửi qua Email và xác nhận đặt lại mật khẩu mới. | GUEST, User | Bắt buộc | `AUTH-04` |
| `FR-AUTH-06` | Đổi mật khẩu cá nhân | Hệ thống cho phép người dùng đang đăng nhập đổi mật khẩu của chính mình sau khi xác minh mật khẩu hiện tại. | CUSTOMER, STAFF, ADMIN | Bắt buộc | `AUTH-05` |
| `FR-PRO-01` | Quản lý hồ sơ cá nhân & Ảnh đại diện | Hệ thống cho phép người dùng xem, cập nhật Họ tên, Số điện thoại và tải ảnh đại diện lên dịch vụ lưu trữ đám mây Cloudinary. | CUSTOMER, STAFF, ADMIN | Bắt buộc | `PRO-01`, `PRO-02` |
| `FR-USR-01` | Quản trị tài khoản người dùng | Hệ thống cho phép ADMIN xem danh sách (tìm kiếm, lọc, phân trang), xem chi tiết, tạo mới, cập nhật thông tin, gán Role, bật/tắt trạng thái `is_active`, đặt lại mật khẩu tạm thời và xóa mềm người dùng (chặn xóa tài khoản `ADMIN`). | ADMIN | Bắt buộc | `USR-01` .. `USR-06` |
| `FR-RBAC-01` | Kiểm soát truy cập dựa trên Vai trò & Quyền hạn (RBAC) | Hệ thống phân quyền theo 3 vai trò cố định (`ADMIN`, `STAFF`, `CUSTOMER`) ánh xạ tới danh mục Permission chi tiết (`role_permissions`), kiểm tra quyền ở cấp độ phương thức API và cung cấp màn hình tra cứu Role/Permission chỉ đọc cho ADMIN. | ADMIN, SYSTEM | Bắt buộc | `RBAC-01`, `RBAC-02`, `AUTH-06` |

---

### 2.2 Phân hệ 2: Quản trị Dữ liệu Nền Hạ tầng Hàng không (Master Data & Seat Configuration)

| Mã FR | Tên Yêu cầu | Mô tả Chi tiết Yêu cầu Thiết kế | Actor | Mức ưu tiên | Mã UC liên kết |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `FR-MD-01` | Quản lý Hãng hàng không (Airline) | Hệ thống cung cấp API công khai xem các hãng bay đang hoạt động và API quản trị cho phép ADMIN thêm, sửa, bật/tắt trạng thái, xóa mềm (đơn lẻ hoặc hàng loạt) hãng hàng không (`airline_code`, `airline_name`, `country`, `logo_url`). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `AIR-01` .. `AIR-05` |
| `FR-MD-02` | Quản lý Thành phố (City) | Hệ thống cho phép tra cứu công khai và quản trị CRUD danh mục thành phố (`city_code`, `city_name`, `country`, `image_url`). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `CITY-01` .. `CITY-05` |
| `FR-MD-03` | Quản lý Sân bay (Airport) | Hệ thống cho phép tra cứu công khai (lọc theo thành phố) và quản trị CRUD danh mục sân bay (`airport_code` chuẩn IATA, `airport_name`, `city_id`, tọa độ `latitude`/`longitude`). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `APT-01` .. `APT-05` |
| `FR-MD-04` | Quản lý Tàu bay (Aircraft) | Hệ thống cho phép STAFF/ADMIN tra cứu và ADMIN quản trị CRUD danh mục tàu bay (`aircraft_code`, `model`, `manufacturer`, tổng sức chứa `seat_capacity > 0`, vị trí lối đi `aisle_after`). | STAFF, ADMIN | Bắt buộc | `AC-01` .. `AC-05` |
| `FR-MD-05` | Quản lý Loại ghế (Seat Type) | Hệ thống cho phép quản trị danh mục loại ghế (`seat_type_code`, `seat_type_name`, khoang ghế `seat_class`, phụ thu mặc định `surcharge`, màu hiển thị `color_hex`); chặn xóa mềm loại ghế đang được sơ đồ tàu bay sử dụng. | STAFF, ADMIN | Bắt buộc | `STYPE-01` .. `STYPE-05` |
| `FR-MD-06` | Cấu hình Sơ đồ ghế Tàu bay (Aircraft Seat Map) | Hệ thống cho phép ADMIN thiết lập và lưu thay thế nguyên tử toàn bộ sơ đồ ghế vật lý (`aircraft_seats`: hàng, cột, loại ghế) của tàu bay; kiểm tra tổng số ghế khớp `seat_capacity` và chỉ cho phép ghi đè khi tàu bay chưa phát sinh tồn ghế chuyến bay. | STAFF, ADMIN | Bắt buộc | `SEAT-01` |

---

### 2.3 Phân hệ 3: Quản lý Khuyến mãi, Voucher & Tin tức (Promotion, Voucher & News)

| Mã FR | Tên Yêu cầu | Mô tả Chi tiết Yêu cầu Thiết kế | Actor | Mức ưu tiên | Mã UC liên kết |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `FR-PRM-01` | Quản lý Chương trình Khuyến mãi tự động (Promotion) | Hệ thống cho phép ADMIN tạo, cập nhật, bật/tắt, xóa mềm chương trình khuyến mãi tự động (`PERCENT` hoặc `AMOUNT`, trần giảm, giá tối thiểu, loại hành trình, thời hạn) kèm phạm vi áp dụng (`promotion_scopes`: Hãng, Hạng vé, Tuyến, Chuyến bay) và danh sách chuyến bay loại trừ (`promotion_excluded_flights`). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `PROMO-01` .. `PROMO-05` |
| `FR-VOU-01` | Quản lý Định nghĩa Voucher | Hệ thống cho phép ADMIN quản trị CRUD định nghĩa Voucher (`GLOBAL` hoặc `ASSIGNED`) kèm điều kiện giá trị đơn tối thiểu (`min_order_amount`), trần giảm, giới hạn số lượt nhận (`claim_limit`), phạm vi áp dụng (`voucher_scopes`) và chuyến bay loại trừ (`voucher_excluded_flights`). | STAFF, ADMIN | Bắt buộc | `VOU-02` .. `VOU-04` |
| `FR-VOU-02` | Kho Voucher, Nhận Voucher & Phát tặng vào Ví | Hệ thống cho phép CUSTOMER xem Kho Voucher `GLOBAL` và nhận (`Claim`) voucher vào Ví cá nhân (`user_vouchers`) với kiểm soát chống nhận vượt `claim_limit`; đồng thời cho phép ADMIN phát tặng (`Assign`) voucher trực tiếp cho danh sách khách hàng. | CUSTOMER, ADMIN | Bắt buộc | `VOU-01`, `VOU-05`, `VOU-06`, `VOU-07` |
| `FR-NWS-01` | Quản lý Chuyên mục Tin tức (News Category) | Hệ thống cho phép xem công khai và quản trị CRUD chuyên mục tin tức; chặn xóa mềm chuyên mục đang có bài viết liên kết. | GUEST, CUSTOMER, STAFF, ADMIN | Cao | `NEWS-CAT-01` .. `NEWS-CAT-05` |
| `FR-NWS-02` | Quản lý & Xuất bản Bài viết Tin tức (News) | Hệ thống cho phép ADMIN soạn thảo bài viết (quan hệ N–N với chuyên mục), lọc mã độc HTML chống XSS bằng `jsoup` và điều khiển vòng đời `DRAFT` → `PUBLISHED` (bắt buộc ≥ 1 chuyên mục) ↔ `UNPUBLISHED`. Khách hàng chỉ xem được bài viết `PUBLISHED`. | GUEST, CUSTOMER, STAFF, ADMIN | Cao | `NEWS-01` .. `NEWS-07` |

---

### 2.4 Phân hệ 4: Quản lý Chuyến bay, Định giá & Tồn ghế (Flight, Fare & Seat Inventory)

| Mã FR | Tên Yêu cầu | Mô tả Chi tiết Yêu cầu Thiết kế | Actor | Mức ưu tiên | Mã UC liên kết |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `FR-FLT-01` | Quản lý Lịch bay & Chuyến bay bổ sung | Hệ thống cho phép STAFF/ADMIN tạo và cập nhật chuyến bay (bao gồm chuyến bay bổ sung tham chiếu `parent_flight_id`), yêu cầu tàu bay đã đủ sơ đồ ghế, khởi tạo ở trạng thái `DRAFT` + `CLOSED` và khóa thay đổi tàu bay/tuyến bay khi đã có đặt chỗ. | STAFF, ADMIN | Bắt buộc | `FLT-01` .. `FLT-04`, `FLT-07` |
| `FR-FLT-02` | Điều hành Trạng thái Vận hành & Mở bán Chuyến bay | Hệ thống tách biệt Trạng thái vận hành (`DRAFT`, `SCHEDULED`, `BOARDING`, `DELAYED`, `DEPARTED`, `ARRIVED`, `CANCELLED`) và Trạng thái mở bán (`OPEN`, `CLOSED`); chỉ cho phép mở bán (`OPEN`) khi chuyến bay đã có bảng giá `FlightFare` và tồn ghế `FlightSeat`. | STAFF, ADMIN | Bắt buộc | `FLT-05`, `FLT-06` |
| `FR-FLT-03` | Tìm kiếm Chuyến bay Một chiều & Khứ hồi | Hệ thống cho phép GUEST/CUSTOMER tìm kiếm chuyến bay thẳng theo điểm đi, điểm đến, ngày đi/về, số lượng hành khách (`ADULT`, `CHILD`, `INFANT`), lọc/sắp xếp kết quả và trả về giá trọn gói theo từng hạng vé kèm khuyến mãi tự động tốt nhất. | GUEST, CUSTOMER | Bắt buộc | `SRCH-01`, `SRCH-02` |
| `FR-FAR-01` | Quản lý Hạng vé (`FareClass`) | Hệ thống cho phép quản trị CRUD danh mục hạng vé theo hãng hàng không và khoang ghế (`ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`). | STAFF, ADMIN | Bắt buộc | `FCL-01` .. `FCL-05` |
| `FR-FAR-02` | Quản lý Quy định Hoàn vé theo Phiên bản (`FareRule`) | Hệ thống cho phép cấu hình quy định hoàn vé (`is_refundable`, số giờ hủy tối thiểu trước giờ bay, `% hoàn`) với số `version` tự động tăng theo từng hạng vé và cung cấp API tra cứu công khai quy định mới nhất. | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `FRL-01` .. `FRL-05` |
| `FR-FAR-03` | Quản lý Gói Hành lý Ký gửi (`BaggageOption`) | Hệ thống cho phép tra cứu công khai và quản trị CRUD các gói hành lý mua thêm theo hãng hàng không (`name`, `weight_kg`, `price`). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `BAG-01` .. `BAG-05` |
| `FR-FAR-04` | Định giá Chuyến bay theo Thời hạn Hiệu lực (`FlightFare`) | Hệ thống cho phép STAFF/ADMIN cấu hình giá người lớn (`base_fare` + `tax_fee`) cho từng hạng vé trên chuyến bay theo khoảng thời gian `[effective_from, effective_to)` không chồng lấn, tự động suy diễn giá trẻ em (75%) và em bé (10%). | STAFF, ADMIN | Bắt buộc | `FFR-01` .. `FFR-04` |
| `FR-INV-01` | Quản lý Tồn ghế Chuyến bay & Khóa/Mở khóa Ghế (`FlightSeat`) | Hệ thống cho phép sinh tồn ghế chuyến bay từ sơ đồ ghế tàu bay, hiển thị sơ đồ ghế trực quan cho khách/quản trị và cho phép STAFF/ADMIN khóa (`BLOCKED`) hoặc mở khóa (`AVAILABLE`) các ghế chưa bị khách giữ/đặt. | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `INV-01` .. `INV-03` |

---

### 2.5 Phân hệ 5: Đặt vé, Giữ ghế, Thanh toán, Vé điện tử, Thông báo & Thống kê (Booking Core)

| Mã FR | Tên Yêu cầu | Mô tả Chi tiết Yêu cầu Thiết kế | Actor | Mức ưu tiên | Mã UC liên kết |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `FR-BKG-01` | Khởi tạo Đơn đặt vé & Chụp Bảng giá 4 Bước | Hệ thống cho phép CUSTOMER tạo đơn đặt vé (`ONE_WAY` hoặc `ROUND_TRIP`), chụp cố định (`Price Snapshot`) hạng vé, phiên bản quy định hoàn vé, giá vé gốc, mức giảm khuyến mãi tự động, mức giảm voucher, phụ thu ghế và hành lý, với thời hạn thanh toán 15 phút (`PENDING_PAYMENT`). | CUSTOMER | Bắt buộc | `BK-01`, `BK-02` |
| `FR-BKG-02` | Quản lý Hành khách, Hành lý & Voucher trong Đơn đặt vé | Hệ thống kiểm tra quy tắc hành khách (1–9 người, ≥ 1 `ADULT`, `INFANT ≤ ADULT`), cho phép cập nhật hành khách, chọn gói hành lý ký gửi và áp dụng/gỡ Voucher từ ví cá nhân khi đơn đang chờ thanh toán. | CUSTOMER | Bắt buộc | `PSG-01` .. `PSG-03`, `BK-07`, `BK-08` |
| `FR-BKG-03` | Chọn & Giữ ghế Tạm thời 15 phút Chống trùng 3 Lớp | Hệ thống cho phép CUSTOMER chọn ghế cho hành khách (`ADULT`, `CHILD`) với cơ chế chống đặt trùng 3 lớp (Redis Lock + Conditional Atomic SQL Update `@Version` + Partial Unique Index) và tự động thu hồi ghế/đơn khi quá hạn 15 phút. | CUSTOMER, SYSTEM | Bắt buộc | `HOLD-01`, `HOLD-02` |
| `FR-BKG-04` | Tra cứu, Xem & Hủy Đơn đặt vé | Hệ thống cho phép GUEST/CUSTOMER tra cứu đơn công khai bằng `booking_code` + `email`; cho phép CUSTOMER xem/hủy đơn của mình và STAFF/ADMIN xem/hủy đơn toàn hệ thống (giải phóng ghế, voucher, vé điện tử). | GUEST, CUSTOMER, STAFF, ADMIN | Bắt buộc | `BK-03` .. `BK-06` |
| `FR-PAY-01` | Thanh toán Trực tuyến Đa cổng & Thử lại Thanh toán | Hệ thống tích hợp cổng thanh toán VNPay (HMAC-SHA512), payOS VietQR (Webhook HMAC-SHA256) và Mock Gateway; đảm bảo xử lý Callback bất đồng bộ chống trùng lặp (Idempotent), cho phép thử lại thanh toán (`Retry`) khi đơn còn hạn và tự động chuyển Booking sang `CONFIRMED` khi thanh toán thành công. | CUSTOMER, PAYMENT GATEWAY | Bắt buộc | `PAY-01` .. `PAY-03` |
| `FR-TKT-01` | Phát hành Vé điện tử & Xác thực Mã QR | Hệ thống tự động phát hành vé điện tử (`e_tickets`) cho từng hành khách trên từng chặng bay ngay khi thanh toán thành công, gửi Email xác nhận và cung cấp API xác thực mã QR công khai có che thông tin nhạy cảm (PII Masking). | CUSTOMER, GUEST, STAFF, ADMIN, SYSTEM | Bắt buộc | `TKT-01`, `TKT-02` |
| `FR-NOT-01` | Thông báo In-app & Email theo Sự kiện | Hệ thống tự động phát thông báo In-app cho các sự kiện nghiệp vụ chuyến bay, đặt vé, voucher và **hỗ trợ trực tuyến (tin nhắn mới từ khách hàng, phản hồi từ nhân viên/quản trị viên, chuyển tiếp hội thoại cho nhân viên)** với cơ chế chống trùng bằng `dedupe_key`, hỗ trợ kiểm tra định kỳ 60 giây (Polling), đánh dấu đã đọc, điều hướng sâu tới màn hình tương ứng và tự động dọn dẹp thông báo quá 90 ngày. | CUSTOMER, STAFF, ADMIN, SYSTEM | Cao | `NOTI-01`, `NOTI-02` |
| `FR-DSH-01` | Bảng điều khiển Vận hành & Thống kê Doanh thu | Hệ thống cung cấp `Operational Dashboard` cho STAFF/ADMIN (theo dõi chuyến bay và tỷ lệ ghế) và `Overview & Revenue Dashboard` riêng cho ADMIN (theo dõi tổng quan doanh thu và thống kê đặt chỗ). | STAFF, ADMIN | Cao | `DASH-01`, `DASH-02` |
| `FR-CHT-01` | Chat Hỗ trợ Trực tuyến Thời gian thực (Customer Live Chat) | Hệ thống cho phép `CUSTOMER` đã đăng nhập mở hoặc tái sử dụng cuộc hội thoại đang hoạt động (`WAITING`/`OPEN`) qua Floating Chat Widget, gửi/nhận tin nhắn tức thời qua WebSocket STOMP (hỗ trợ văn bản, trích dẫn phản hồi `reply_to_message_id`, ảnh đính kèm qua Cloudinary, thẻ đơn đặt vé `BOOKING_CARD`), xem trạng thái đang nhập (`TYPING`), đã đọc (`READ_RECEIPT`) và trạng thái trực tuyến của đội hỗ trợ. | CUSTOMER, SYSTEM | Cao | `CHAT-01`, `CHAT-02` |
| `FR-CHT-02` | Hộp thư Hỗ trợ, Tự động Phân bổ & Tiếp nhận Chống Tranh chấp | Hệ thống cung cấp màn hình **Support Chat Inbox** 3 cột cho `STAFF`/`ADMIN` (Danh sách hội thoại theo tab `WAITING`/`MINE`/`ALL`/`CLOSED`, Khung chat realtime, Panel thông tin khách & đơn vé). Hỗ trợ tự động phân bổ hội thoại cho nhân viên đang trực tuyến ít việc nhất (Hybrid Auto-Routing), bấm **Tiếp nhận** từ hàng chờ bằng Atomic SQL Update chống tranh chấp, **Trả về hàng chờ** (`release`) và **Đóng hội thoại** (`close`). | STAFF, ADMIN, SYSTEM | Cao | `CHAT-03`, `CHAT-04` |
| `FR-CHT-03` | Chuyển tiếp / Chuyển giao Hội thoại Hỗ trợ (Conversation Forwarding / Reassign) | Hệ thống cho phép `ADMIN` (quyền `CHAT_SUPPORT_REASSIGN`) xem danh sách nhân viên hỗ trợ kèm trạng thái trực tuyến & tải hiện tại, chuyển tiếp/chuyển giao một hội thoại (`WAITING` hoặc `OPEN`) cho `STAFF`/`ADMIN` đích, tự động ghi nhận `SYSTEM_NOTICE` trong khung chat và cập nhật realtime tới các bên liên quan. | ADMIN, STAFF, SYSTEM | Cao | `CHAT-05` |
| `FR-CHT-04` | Thông báo In-app cho Luồng Chat Hỗ trợ | Hệ thống tự động tạo thông báo In-app (không tự gửi cho chính người thao tác) cho 4 luồng: (1) Khách hàng gửi tin nhắn → thông báo tới `ADMIN` và `STAFF` phụ trách (hoặc nhóm hỗ trợ nếu chưa có người nhận); (2) `ADMIN` phản hồi → thông báo tới `CUSTOMER`; (3) `STAFF` phản hồi → thông báo tới `CUSTOMER`; (4) `ADMIN` chuyển tiếp/gán hội thoại → thông báo tới `STAFF` được chỉ định. Khi nhấn vào thông báo sẽ điều hướng thẳng đến hội thoại tương ứng. | CUSTOMER, STAFF, ADMIN, SYSTEM | Cao | `CHAT-06`, `NOTI-01`, `NOTI-02` |

---

## 3. Đặc tả Yêu cầu Phi Chức năng (Non-Functional Requirements — NFR)

### 3.1 Hiệu năng & Khả năng Chịu tải (Performance & Scalability)
- **`NFR-PERF-01` (Thời gian phản hồi API):** Các API tra cứu danh mục và tìm kiếm chuyến bay (`/api/public/flights/search`) phải có thời gian phản hồi trung bình dưới `500ms` ở mức tải đồng thời 100 yêu cầu/giây nhờ sử dụng chỉ mục kết hợp (`Composite Index`) trên tuyến bay, thời gian khởi hành và trạng thái mở bán.
- **`NFR-PERF-02` (Tối ưu truy vấn ORM):** Toàn bộ quan hệ thực thể nhiều-một (`@ManyToOne`) trong tầng truy cập dữ liệu bắt buộc thiết lập cơ chế nạp trễ (`FetchType.LAZY`), kết hợp truy vấn gom nhóm để loại bỏ hoàn toàn hiện tượng `N+1 Query`.
- **`NFR-PERF-03` (Tối ưu hiển thị Giao diện):** Ứng dụng Frontend phải áp dụng cơ chế nạp trễ theo phân khu đường dẫn (`Lazy-loaded Routes`), chiến lược phát hiện thay đổi `ChangeDetectionStrategy.OnPush` và tải ảnh trễ (`loading="lazy"`), đảm bảo các chỉ số trải nghiệm trang đạt chuẩn (LCP < 2.5s, INP < 200ms, CLS < 0.1).
- **`NFR-PERF-04` (Độ trễ, Độ tin cậy & Trải nghiệm Giao diện Chat Realtime):**
  - **Độ trễ truyền tin WebSocket STOMP:** Thời gian từ lúc người gửi phát tin nhắn qua WebSocket (`/ws`) đến khi phía đối diện nhận sự kiện `MESSAGE_NEW` phải đạt dưới `300ms` trong điều kiện mạng nội địa ổn định; kết nối hỗ trợ heartbeat `10s`, tự động kết nối lại (`reconnectDelay = 5s`) và tự động đồng bộ tin nhắn bị lỡ qua REST (`after_id`) sau khi phục hồi mạng.
  - **Hạ tầng Reverse Proxy WebSocket:** Nginx Reverse Proxy bắt buộc cấu hình nâng cấp giao thức HTTP/1.1 (`Upgrade`, `Connection "upgrade"`), tắt bộ đệm (`proxy_buffering off`) và thiết lập thời gian chờ kết nối dài (`proxy_read_timeout`, `proxy_send_timeout`) để không ngắt kết nối WebSocket khi nhàn rỗi.
  - **Trải nghiệm Responsive & Tương tác Chat:** Giao diện chat cho cả `CUSTOMER` (Floating Widget) và `STAFF`/`ADMIN` (Support Inbox) phải hiển thị cân đối (có khoảng đệm ngoài hợp lý, không tràn ngang ở `375px`, `768px`, `1440px`), ẩn thanh cuộn dọc trực quan trong khi vẫn cuộn mượt, tự động cuộn xuống cuối khi mở hội thoại hoặc có tin mới, và xóa sạch nội dung ô nhập ngay khi nhấn `Enter` để gửi (vẫn hỗ trợ `Shift+Enter` xuống dòng và an toàn với bộ gõ IME tiếng Việt).

### 3.2 Tính Toàn vẹn Dữ liệu & Xử lý Đồng thời (Concurrency & Data Integrity)
- **`NFR-CONC-01` (Chống bán trùng ghế tuyệt đối — Zero Overbooking):** Khi nhiều khách hàng cùng chọn một ghế vật lý trên cùng một chuyến bay tại cùng một thời điểm, hệ thống bắt buộc đảm bảo chỉ duy nhất 1 giao dịch giữ ghế thành công thông qua kiến trúc khóa 3 lớp (Redis Distributed Lock + Câu lệnh SQL `UPDATE ... WHERE status = 'AVAILABLE'` kèm `@Version` + Partial Unique Index trên cơ sở dữ liệu).
- **`NFR-CONC-02` (Chống nhận vượt số lượng Voucher):** Thao tác nhận Voucher `GLOBAL` phải thực hiện bằng câu lệnh cập nhật nguyên tử có điều kiện (`claimed_count < claim_limit`) kết hợp ràng buộc duy nhất `UNIQUE (user_id, voucher_id)`.
- **`NFR-CONC-03` (Tính lũy đẳng khi xử lý Thanh toán — Payment Callback Idempotency):** Mọi gói tin IPN / Webhook / Callback từ cổng thanh toán phải được kiểm tra khóa duy nhất `(gateway_name, gateway_transaction_id)` trong giao dịch ACID để đảm bảo không bao giờ xác nhận trùng hoặc phát hành vé điện tử hai lần cho cùng một giao dịch.
- **`NFR-CONC-04` (Chống tranh chấp tiếp nhận hội thoại hỗ trợ):** Thao tác tiếp nhận hội thoại từ hàng chờ (`WAITING → OPEN`) bắt buộc thực thi bằng câu lệnh SQL cập nhật nguyên tử có điều kiện (`WHERE id = :id AND status = 'WAITING' AND assigned_staff_id IS NULL`) kết hợp `@Version`, đảm bảo chỉ duy nhất một nhân viên tiếp nhận thành công khi nhiều người bấm cùng lúc; mỗi khách hàng chỉ có tối đa 01 hội thoại đang hoạt động (`WAITING`/`OPEN`) nhờ Partial Unique Index.
- **`NFR-DATA-01` (Bảo toàn Lịch sử & Xóa mềm):** Toàn bộ thực thể danh mục và người dùng sử dụng cơ chế xóa mềm (`is_deleted`, `deleted_at`). Dữ liệu giá vé, khuyến mãi, quy định hoàn vé, phụ thu ghế và giá hành lý phải được chụp cố định (`Snapshot`) vào đơn đặt vé tại thời điểm giao dịch để việc thay đổi cấu hình danh mục về sau không làm sai lệch đơn hàng lịch sử.

### 3.3 Bảo mật & Kiểm soát Truy cập (Security & Privacy)
- **`NFR-SEC-01` (Xác thực Stateless Slim JWT & Redis RBAC):** Hệ thống sử dụng chuẩn JWT ký bằng thuật toán `HMAC-SHA256`. Để tối ưu kích thước header và cho phép thu hồi quyền tức thời, Access Token chỉ mang các thông tin định danh tối thiểu (`sub`, `jti`, `type`, `roles`, `iat`, `exp`); danh sách Permission chi tiết được tra cứu từ bộ nhớ đệm Redis (`CachedAuthorities`) và đối chiếu với danh sách Token bị thu hồi (`InvalidatedToken`).
- **`NFR-SEC-02` (Chống tham chiếu đối tượng trực tiếp không an toàn — Anti-IDOR):** Tất cả các endpoint cá nhân (`/api/bookings/**`, `/api/my-vouchers/**`, `/api/payments/**`, `/api/notifications/**`, `/api/chat/**`) và các kênh STOMP (`/topic/chat/conversations/{id}`, `/topic/chat/queue`, `/app/chat.send`) bắt buộc đối chiếu `user_id` chủ sở hữu và quyền hạn từ JWT/Redis RBAC, tuyệt đối không tin tưởng định danh gửi từ phía Client và không truyền JWT qua URL query string.
- **`NFR-SEC-03` (Phòng chống tấn công XSS & SQL Injection):** Mọi nội dung HTML động (bài viết tin tức, mô tả khuyến mãi) phải được làm sạch hai tầng bằng thư viện `jsoup` ở Backend và `DOMPurify` ở Frontend. Mọi truy vấn cơ sở dữ liệu đều sử dụng tham số hóa qua JPA / Specification.
- **`NFR-SEC-04` (Bảo vệ thông tin định danh cá nhân — PII Protection):** Mật khẩu người dùng bắt buộc băm bằng `BCrypt`. Các API xác thực vé điện tử công khai qua mã QR bắt buộc ẩn một phần thông tin định danh nhạy cảm của hành khách.

### 3.4 Khả năng Bảo trì, Mở rộng & Chuẩn hóa Hợp đồng Giao tiếp (Maintainability & Interoperability)
- **`NFR-ARCH-01` (Kiến trúc Phân tầng Nghiêm ngặt & Tách biệt DTO):** Hệ thống Backend tuân thủ kiến trúc phân tầng `Controller → Service → Repository → Entity`. Tuyệt đối không trả trực tiếp thực thể JPA ra ngoài API; toàn bộ dữ liệu vào/ra phải đi qua lớp DTO và được ánh xạ qua `MapStruct`.
- **`NFR-ARCH-02` (Chuẩn hóa Khung Phản hồi API — Standard Envelope):** 100% phản hồi từ WebAPI (kể cả thành công và lỗi) đều được bọc trong cấu trúc chuẩn `ApiResponse<T>` (`code`, `message`, `data`) với quy ước đặt tên trường JSON theo `snake_case` toàn cục và giữ nguyên các trường có giá trị `null` để cố định hợp đồng giao tiếp với Frontend.
- **`NFR-ARCH-03` (Quản lý Phiên bản Lược đồ CSDL):** Toàn bộ cấu trúc bảng, ràng buộc toàn vẹn, chỉ mục và dữ liệu khởi tạo (RBAC, danh mục chuẩn) phải được định nghĩa và kiểm soát phiên bản tự động thông qua các kịch bản di trú `Flyway Migration`.
