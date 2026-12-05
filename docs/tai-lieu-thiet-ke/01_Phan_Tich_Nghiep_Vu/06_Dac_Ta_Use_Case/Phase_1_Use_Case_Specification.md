# ĐẶC TẢ USE CASE — PHASE 1: NỀN TẢNG, QUẢN TRỊ & DỮ LIỆU NỀN (FOUNDATION & MASTER DATA)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phiên bản:** v2.4 (Bản chuẩn hóa thiết kế hệ thống)  
**Phạm vi Phase 1:** Authentication & Account, Profile, User Management, RBAC (Role & Permission), Master Data (Airline, City, Airport, Aircraft, Seat Type, Aircraft Seat Configuration), Promotion, Voucher & Wallet, News & News Category.

---

## 1. Quy ước Đặc tả Use Case

1. **Đánh số bước luồng sự kiện:**
   - **Basic Flow (Luồng cơ bản):** Đánh số thứ tự tuần tự `1.`, `2.`, `3.`, ... thể hiện trình tự tương tác chuẩn giữa Actor và Hệ thống khi mọi điều kiện đều hợp lệ.
   - **Alternative Flow (Luồng thay thế):** Đánh số bám trực tiếp vào bước của Basic Flow mà nó rẽ nhánh (ví dụ: `3a.`, `3b.`, `4a.`), dùng cho các lựa chọn nghiệp vụ hợp lệ khác (như tìm kiếm, lọc, sắp xếp, phân trang, hủy thao tác hoặc chọn tùy chọn khác).
   - **Exceptional Flow (Luồng ngoại lệ):** Đánh số bám trực tiếp vào bước của Basic Flow xảy ra lỗi hoặc vi phạm quy tắc (ví dụ: `2a.`, `4a.`, `5a.`), dùng cho các trường hợp dữ liệu không hợp lệ, trùng mã, thiếu quyền truy cập, vi phạm ràng buộc toàn vẹn hoặc lỗi dịch vụ.
2. **Nguyên tắc Trạng thái & Xóa mềm (Soft Delete):**
   - Các thực thể danh mục dùng cờ `is_active` (`true`/`false`) để bật/tắt trạng thái sử dụng. Việc bật/tắt trạng thái được tích hợp trong nhóm chức năng Cập nhật (Update / Toggle Active), không tách thành Use Case độc lập.
   - Toàn bộ thao tác xóa dữ liệu danh mục và người dùng là **Xóa mềm (Soft Delete)** thông qua cờ `is_deleted = true` và dấu thời gian `deleted_at`.

---

## 2. Danh mục Use Case (Use Case Catalogue — Phase 1)

| STT | Mã UC | Tên Use Case | Tác nhân (Actor) | Mô tả tóm tắt |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `AUTH-01` | Register | GUEST | Đăng ký tài khoản khách hàng (CUSTOMER) mới và đăng nhập thẳng vào trang chủ. |
| 2 | `AUTH-02` | Login | GUEST / CUSTOMER / STAFF / ADMIN | Đăng nhập hệ thống và nhận cặp Access/Refresh Token. |
| 3 | `AUTH-03` | Logout | CUSTOMER / STAFF / ADMIN | Đăng xuất và thu hồi hiệu lực phiên đăng nhập hiện tại. |
| 4 | `AUTH-04` | Password Reset | GUEST / CUSTOMER / STAFF / ADMIN | Yêu cầu và xác nhận đặt lại mật khẩu khi quên mật khẩu. |
| 5 | `AUTH-05` | Change Password | CUSTOMER / STAFF / ADMIN | Đổi mật khẩu của tài khoản đang đăng nhập. |
| 6 | `AUTH-06` | Authentication & Authorization | SYSTEM | Xác thực token, làm mới phiên và kiểm tra quyền truy cập (RBAC). |
| 7 | `AUTH-07` | Google Sign-In / Sign-Up | GUEST / CUSTOMER / STAFF / ADMIN | Đăng nhập hoặc tự động đăng ký bằng tài khoản Google (OAuth2 GIS) và vào thẳng trang chủ. |
| 7 | `PRO-01` | View Profile | CUSTOMER / STAFF / ADMIN | Xem thông tin hồ sơ cá nhân của chính mình. |
| 8 | `PRO-02` | Update Profile | CUSTOMER / STAFF / ADMIN | Cập nhật hồ sơ cá nhân và tải lên ảnh đại diện (Avatar). |
| 9 | `USR-01` | View User List | ADMIN | Xem, tìm kiếm, lọc và phân trang danh sách người dùng. |
| 10 | `USR-02` | View User Detail | ADMIN | Xem thông tin chi tiết một tài khoản người dùng. |
| 11 | `USR-03` | Create User | ADMIN | Tạo tài khoản người dùng mới và gán vai trò (Role). |
| 12 | `USR-04` | Update User | ADMIN | Cập nhật thông tin người dùng, đổi vai trò và bật/tắt trạng thái hoạt động. |
| 13 | `USR-05` | Soft Delete User | ADMIN | Xóa mềm tài khoản người dùng (không áp dụng cho tài khoản ADMIN). |
| 14 | `USR-06` | Reset User Password | ADMIN | Đặt lại mật khẩu cho người dùng và cấp mật khẩu tạm thời. |
| 15 | `RBAC-01` | View Role | ADMIN | Xem danh mục vai trò cố định của hệ thống (CUSTOMER, STAFF, ADMIN). |
| 16 | `RBAC-02` | View Permission | ADMIN | Xem và lọc danh mục quyền hạn (Permission Catalog) theo phân hệ. |
| 17 | `AIR-01` | View Airline List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách hãng hàng không theo phạm vi quyền. |
| 18 | `AIR-02` | Create Airline | ADMIN | Tạo mới hãng hàng không. |
| 19 | `AIR-03` | Update Airline | ADMIN | Cập nhật thông tin hãng hàng không và bật/tắt trạng thái hoạt động. |
| 20 | `AIR-04` | Soft Delete Airline | ADMIN | Xóa mềm hãng hàng không chưa phát sinh ràng buộc. |
| 21 | `AIR-05` | View Airline Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem thông tin chi tiết một hãng hàng không. |
| 22 | `CITY-01` | View City List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách thành phố theo phạm vi quyền. |
| 23 | `CITY-02` | Create City | ADMIN | Tạo mới thành phố. |
| 24 | `CITY-03` | Update City | ADMIN | Cập nhật thông tin thành phố và bật/tắt trạng thái hoạt động. |
| 25 | `CITY-04` | Soft Delete City | ADMIN | Xóa mềm thành phố chưa phát sinh ràng buộc. |
| 26 | `CITY-05` | View City Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem thông tin chi tiết một thành phố. |
| 27 | `APT-01` | View Airport List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách sân bay theo phạm vi quyền. |
| 28 | `APT-02` | Create Airport | ADMIN | Tạo mới sân bay và liên kết với thành phố. |
| 29 | `APT-03` | Update Airport | ADMIN | Cập nhật thông tin sân bay và bật/tắt trạng thái hoạt động. |
| 30 | `APT-04` | Soft Delete Airport | ADMIN | Xóa mềm sân bay chưa phát sinh ràng buộc. |
| 31 | `APT-05` | View Airport Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem thông tin chi tiết một sân bay. |
| 32 | `AC-01` | View Aircraft List | STAFF / ADMIN | Xem danh sách tàu bay trong khu vực quản trị. |
| 33 | `AC-02` | Create Aircraft | ADMIN | Tạo mới tàu bay kèm thông số sức chứa và cấu hình lối đi. |
| 34 | `AC-03` | Update Aircraft | ADMIN | Cập nhật thông tin tàu bay và bật/tắt trạng thái hoạt động. |
| 35 | `AC-04` | Soft Delete Aircraft | ADMIN | Xóa mềm tàu bay chưa phát sinh ràng buộc chuyến bay. |
| 36 | `AC-05` | View Aircraft Detail | STAFF / ADMIN | Xem chi tiết thông số tàu bay. |
| 37 | `STYPE-01` | View Seat Type List | STAFF / ADMIN | Xem danh mục loại ghế (tiêu chuẩn, cửa sổ, lối đi, thoát hiểm, thương gia...). |
| 38 | `STYPE-02` | View Seat Type Detail | STAFF / ADMIN | Xem chi tiết một loại ghế, khoang ghế, màu sắc và mức phụ thu mặc định. |
| 39 | `STYPE-03` | Create Seat Type | ADMIN | Tạo mới loại ghế kèm khoang ghế (`seat_class`), phụ thu và mã màu. |
| 40 | `STYPE-04` | Update Seat Type | ADMIN | Cập nhật thông tin loại ghế và bật/tắt trạng thái hoạt động. |
| 41 | `STYPE-05` | Soft Delete Seat Type | ADMIN | Xóa mềm loại ghế chưa được sử dụng trong sơ đồ ghế tàu bay. |
| 42 | `SEAT-01` | Manage Seat Configuration | ADMIN | Xem và cấu hình toàn bộ sơ đồ ghế vật lý (`aircraft_seats`) của tàu bay. |
| 43 | `PROMO-01` | View Promotion List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách chương trình khuyến mãi tự động. |
| 44 | `PROMO-02` | Create Promotion | ADMIN | Tạo chương trình khuyến mãi kèm phạm vi áp dụng và chuyến bay loại trừ. |
| 45 | `PROMO-03` | Update Promotion | ADMIN | Cập nhật khuyến mãi, phạm vi, danh sách loại trừ và trạng thái hoạt động. |
| 46 | `PROMO-04` | Soft Delete Promotion | ADMIN | Xóa mềm chương trình khuyến mãi. |
| 47 | `PROMO-05` | View Promotion Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem chi tiết điều kiện và phạm vi của một chương trình khuyến mãi. |
| 48 | `VOU-01` | View My Vouchers | CUSTOMER | Xem danh sách voucher trong ví voucher cá nhân (`user_vouchers`). |
| 49 | `VOU-02` | Create Voucher | ADMIN | Tạo mới định nghĩa voucher (`GLOBAL` hoặc `ASSIGNED`) kèm phạm vi áp dụng. |
| 50 | `VOU-03` | Update Voucher | ADMIN | Cập nhật định nghĩa voucher, phạm vi áp dụng và bật/tắt trạng thái hoạt động. |
| 51 | `VOU-04` | Soft Delete Voucher | ADMIN | Xóa mềm định nghĩa voucher. |
| 52 | `VOU-05` | View My Voucher Detail | CUSTOMER | Xem chi tiết một voucher đang lưu trong ví cá nhân. |
| 53 | `VOU-06` | Claim Global Voucher | CUSTOMER | Xem kho voucher công khai (`GLOBAL`) và nhận voucher vào ví cá nhân. |
| 54 | `VOU-07` | Assign Voucher to Users | ADMIN | Phát tặng voucher (`ASSIGNED`) trực tiếp vào ví của danh sách khách hàng. |
| 55 | `NEWS-CAT-01` | View News Category List | GUEST / CUSTOMER / STAFF / ADMIN | Xem danh sách chuyên mục tin tức. |
| 56 | `NEWS-CAT-02` | View News Category Detail | ADMIN | Xem chi tiết thông tin chuyên mục tin tức. |
| 57 | `NEWS-CAT-03` | Create News Category | ADMIN | Tạo mới chuyên mục tin tức. |
| 58 | `NEWS-CAT-04` | Update News Category | ADMIN | Cập nhật chuyên mục tin tức và bật/tắt trạng thái hoạt động. |
| 59 | `NEWS-CAT-05` | Soft Delete News Category | ADMIN | Xóa mềm chuyên mục tin tức chưa có bài viết gắn kèm. |
| 60 | `NEWS-01` | View News List | GUEST / CUSTOMER / STAFF / ADMIN | Xem, tìm kiếm và lọc danh sách bài viết tin tức theo chuyên mục. |
| 61 | `NEWS-02` | Create News | ADMIN | Tạo mới bài viết tin tức ở trạng thái bản nháp (`DRAFT`). |
| 62 | `NEWS-03` | Update News | ADMIN | Cập nhật nội dung bài viết và danh sách chuyên mục liên kết. |
| 63 | `NEWS-04` | Publish News | ADMIN | Xuất bản bài viết (`PUBLISHED`) để hiển thị công khai cho khách hàng. |
| 64 | `NEWS-05` | Unpublish News | ADMIN | Ngừng xuất bản bài viết (`UNPUBLISHED`), ẩn khỏi giao diện khách hàng. |
| 65 | `NEWS-06` | Soft Delete News | ADMIN | Xóa mềm bài viết tin tức. |
| 66 | `NEWS-07` | View News Detail | GUEST / CUSTOMER / STAFF / ADMIN | Xem nội dung chi tiết một bài viết tin tức. |

---

## 3. Đặc tả Chi tiết Use Case (Use Case Specifications)

### 3.1 Nhóm Xác thực & Hồ sơ cá nhân (Authentication & Profile)

#### `AUTH-01` — Register (Đăng ký tài khoản)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-01` |
| **UC Name** | Register |
| **Description** | Cho phép khách vãng lai (GUEST) đăng ký tài khoản khách hàng (CUSTOMER) mới bằng email, mật khẩu, họ tên và số điện thoại. |
| **Actor** | GUEST |
| **Pre-condition** | 1. GUEST chưa đăng nhập vào hệ thống.<br>2. Địa chỉ email đăng ký chưa tồn tại trên bất kỳ tài khoản nào đang hoạt động (`is_deleted = false`). |
| **Post-condition** | 1. Bản ghi người dùng mới được khởi tạo với vai trò mặc định là `CUSTOMER`, `auth_provider = 'LOCAL'`, trạng thái `is_active = true`, `is_deleted = false`.<br>2. Mật khẩu được băm an toàn bằng thuật toán BCrypt trước khi lưu trữ.<br>3. Hệ thống cấp ngay cặp JWT Access Token và Refresh Token (lưu Refresh Token vào Redis Whitelist) và chuyển người dùng vào thẳng trang chủ (`/`). |
| **Basic Flow** | 1. GUEST chọn chức năng **Đăng ký tài khoản** trên giao diện.<br>2. Hệ thống hiển thị biểu mẫu đăng ký (Họ tên, Email, Số điện thoại, Mật khẩu, Xác nhận mật khẩu) và nút **Tiếp tục với Google**.<br>3. GUEST nhập đầy đủ thông tin và nhấn **Đăng ký**.<br>4. Hệ thống kiểm tra tính hợp lệ của định dạng dữ liệu đầu vào.<br>5. Hệ thống kiểm tra tính duy nhất của địa chỉ Email trong cơ sở dữ liệu.<br>6. Hệ thống băm mật khẩu, gán vai trò `CUSTOMER` và lưu tài khoản mới.<br>7. Hệ thống cấp cặp Access/Refresh Token (`LoginResponse`), lưu phiên đăng nhập tại trình duyệt và điều hướng thẳng tới trang chủ (`/`). |
| **Alternative Flow** | `3a.` GUEST chọn chuyển sang màn hình **Đăng nhập** nếu đã có tài khoản → Hệ thống điều hướng sang `AUTH-02`.<br>`3b.` GUEST chọn **Tiếp tục với Google** → Hệ thống thực hiện luồng `AUTH-07` và điều hướng thẳng tới trang chủ (`/`). |
| **Exceptional Flow** | `4a.` Dữ liệu thiếu trường bắt buộc, sai định dạng email/số điện thoại hoặc mật khẩu dưới 8 ký tự → Hệ thống từ chối và hiển thị thông báo lỗi tương ứng tại từng trường.<br>`5a.` Địa chỉ Email đã được sử dụng bởi một tài khoản chưa xóa mềm → Hệ thống từ chối tạo tài khoản và báo lỗi trùng Email. |
| **Priority** | 1 (Critical) |

---

#### `AUTH-02` — Login (Đăng nhập)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-02` |
| **UC Name** | Login |
| **Description** | Cho phép người dùng có tài khoản hợp lệ đăng nhập vào hệ thống để nhận cặp Access Token và Refresh Token. |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Tài khoản người dùng đã tồn tại, chưa bị xóa mềm (`is_deleted = false`) và đang hoạt động (`is_active = true`). |
| **Post-condition** | 1. Hệ thống sinh cặp JWT Access Token và Refresh Token hợp lệ.<br>2. Refresh Token được lưu vào bộ nhớ đệm (Whitelist) và danh sách quyền của người dùng được nạp vào bộ nhớ đệm phân quyền.<br>3. Người dùng được điều hướng vào phân khu giao diện tương ứng với vai trò (`CUSTOMER`, `STAFF`, `ADMIN`). |
| **Basic Flow** | 1. Người dùng mở màn hình **Đăng nhập**.<br>2. Hệ thống hiển thị biểu mẫu đăng nhập gồm Email và Mật khẩu.<br>3. Người dùng nhập Email, Mật khẩu và gửi yêu cầu đăng nhập.<br>4. Hệ thống tra cứu tài khoản theo Email, kiểm tra trạng thái hoạt động và đối chiếu mật khẩu đã băm.<br>5. Hệ thống tạo Access Token, tạo Refresh Token, lưu Refresh Token vào bộ nhớ phiên và nạp danh sách quyền theo Role của người dùng.<br>6. Hệ thống trả về cặp Token cùng thông tin tóm tắt của người dùng và chuyển hướng tới màn hình phù hợp. |
| **Alternative Flow** | `3a.` Người dùng chọn **Quên mật khẩu** → Hệ thống điều hướng sang `AUTH-04`.<br>`3b.` Người dùng chọn **Tiếp tục với Google** → Hệ thống thực hiện luồng `AUTH-07` (`POST /api/auth/google`). |
| **Exceptional Flow** | `4a.` Email không tồn tại, tài khoản chỉ đăng nhập Google (`password_hash = null`) hoặc mật khẩu không khớp → Hệ thống từ chối đăng nhập và trả về thông báo sai thông tin xác thực.<br>`4b.` Tài khoản đang bị khóa (`is_active = false`) → Hệ thống từ chối đăng nhập và thông báo tài khoản đã bị vô hiệu hóa. |
| **Priority** | 1 (Critical) |

---

#### `AUTH-03` — Logout (Đăng xuất)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-03` |
| **UC Name** | Logout |
| **Description** | Cho phép người dùng đang đăng nhập kết thúc phiên làm việc và vô hiệu hóa Token hiện tại. |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Người dùng đang có phiên đăng nhập hợp lệ. |
| **Post-condition** | 1. Access Token hiện tại được đưa vào danh sách thu hồi (Blacklist) cho đến khi hết hạn tự nhiên.<br>2. Refresh Token của người dùng bị xóa khỏi bộ nhớ phiên.<br>3. Trình duyệt xóa thông tin phiên cục bộ và chuyển người dùng về trạng thái GUEST. |
| **Basic Flow** | 1. Người dùng chọn chức năng **Đăng xuất**.<br>2. Hệ thống trích xuất định danh Token (`jti`) từ yêu cầu.<br>3. Hệ thống ghi nhận Access Token vào danh sách thu hồi (Blacklist) và xóa Refresh Token tương ứng.<br>4. Hệ thống xóa dữ liệu phiên tại trình duyệt và điều hướng người dùng về trang chủ hoặc trang đăng nhập. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `2a.` Token đã hết hạn hoặc không còn hợp lệ tại thời điểm gửi yêu cầu → Hệ thống vẫn xóa thông tin phiên cục bộ tại trình duyệt và đưa người dùng về trạng thái chưa đăng nhập. |
| **Priority** | 1 (Critical) |

---

#### `AUTH-04` — Password Reset (Khôi phục mật khẩu)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-04` |
| **UC Name** | Password Reset |
| **Description** | Cho phép người dùng khôi phục mật khẩu thông qua mã xác nhận đặt lại mật khẩu (Reset Token) có thời hạn khi quên mật khẩu. |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Tài khoản gắn với Email tồn tại, đang hoạt động (`is_active = true`) và chưa bị xóa mềm (`is_deleted = false`). |
| **Post-condition** | 1. Mật khẩu mới của tài khoản được băm và cập nhật vào cơ sở dữ liệu.<br>2. Mã Reset Token đã sử dụng bị xóa ngay lập tức để chống tái sử dụng. |
| **Basic Flow** | 1. Người dùng chọn chức năng **Quên mật khẩu** và nhập địa chỉ Email đã đăng ký.<br>2. Hệ thống kiểm tra tài khoản tương ứng với Email và sinh mã Reset Token có thời hạn hiệu lực ngắn.<br>3. Hệ thống gửi mã/liên kết khôi phục mật khẩu cho người dùng.<br>4. Người dùng mở biểu mẫu đặt lại mật khẩu, cung cấp Reset Token và nhập mật khẩu mới.<br>5. Hệ thống kiểm tra tính hợp lệ và thời hạn của Reset Token, đồng thời kiểm tra quy tắc độ mạnh mật khẩu mới.<br>6. Hệ thống cập nhật mật khẩu mới đã băm cho tài khoản, xóa Reset Token và thông báo khôi phục mật khẩu thành công. |
| **Alternative Flow** | `1a.` Người dùng yêu cầu gửi lại mã khôi phục khi mã cũ hết hạn → Hệ thống ghi đè/sinh mã Reset Token mới. |
| **Exceptional Flow** | `2a.` Email không tồn tại hoặc tài khoản đang bị vô hiệu hóa → Hệ thống từ chối yêu cầu hoặc trả thông báo lỗi phù hợp.<br>`5a.` Reset Token không tồn tại hoặc đã hết hạn → Hệ thống từ chối cập nhật và yêu cầu thực hiện lại từ bước 1.<br>`5b.` Mật khẩu mới không đáp ứng độ dài tối thiểu (8 ký tự) → Hệ thống yêu cầu nhập lại mật khẩu hợp lệ. |
| **Priority** | 1 (Critical) |

---

#### `AUTH-05` — Change Password (Đổi mật khẩu cá nhân)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-05` |
| **UC Name** | Change Password |
| **Description** | Cho phép người dùng đã đăng nhập tự thay đổi mật khẩu tài khoản của chính mình. |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Người dùng đã đăng nhập và có quyền `PASSWORD_CHANGE_SELF`. |
| **Post-condition** | 1. Mật khẩu mới của chính người dùng được cập nhật an toàn; vai trò và quyền hạn không thay đổi. |
| **Basic Flow** | 1. Người dùng mở mục **Bảo mật / Đổi mật khẩu** trong khu vực tài khoản.<br>2. Hệ thống hiển thị biểu mẫu gồm: Mật khẩu hiện tại, Mật khẩu mới, Xác nhận mật khẩu mới.<br>3. Người dùng nhập thông tin và gửi yêu cầu.<br>4. Hệ thống đối chiếu mật khẩu hiện tại với mật khẩu đã lưu và kiểm tra quy tắc mật khẩu mới.<br>5. Hệ thống băm mật khẩu mới và lưu cập nhật vào cơ sở dữ liệu.<br>6. Hệ thống hiển thị thông báo đổi mật khẩu thành công. |
| **Alternative Flow** | `3a.` Người dùng hủy thao tác trước khi gửi → Hệ thống giữ nguyên mật khẩu cũ. |
| **Exceptional Flow** | `4a.` Mật khẩu hiện tại không chính xác → Hệ thống từ chối cập nhật và báo lỗi sai mật khẩu hiện tại.<br>`4b.` Mật khẩu mới không đạt quy chuẩn (dưới 8 ký tự) hoặc trùng mật khẩu cũ → Hệ thống yêu cầu nhập lại. |
| **Priority** | 1 (Critical) |

---

#### `AUTH-06` — Authentication & Authorization (Xác thực, Làm mới Token & Phân quyền)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-06` |
| **UC Name** | Authentication & Authorization |
| **Description** | Hệ thống tự động kiểm tra tính hợp lệ của JWT Access Token, đối chiếu danh sách thu hồi (Blacklist), nạp danh sách Permission của người dùng và hỗ trợ xoay vòng Refresh Token trước khi thực thi bất kỳ API cần bảo vệ nào. |
| **Actor** | SYSTEM |
| **Pre-condition** | 1. Client gửi yêu cầu HTTP tới một endpoint yêu cầu xác thực hoặc gửi yêu cầu làm mới phiên (`/api/auth/refresh`). |
| **Post-condition** | 1. Yêu cầu chỉ được chuyển tới tầng điều khiển (Controller) khi Token hợp lệ, chưa bị thu hồi và người dùng có đủ Permission yêu cầu. |
| **Basic Flow** | 1. Client gửi yêu cầu kèm `Authorization: Bearer <access_token>` tới hệ thống.<br>2. Bộ lọc bảo mật kiểm tra chữ ký số HS256 và thời hạn của Access Token.<br>3. Hệ thống kiểm tra định danh `jti` của Token không nằm trong danh sách thu hồi (Blacklist).<br>4. Hệ thống nạp danh sách Permission của người dùng từ bộ nhớ đệm phân quyền (hoặc truy vấn từ cơ sở dữ liệu nếu chưa có trong bộ nhớ đệm).<br>5. Hệ thống đối chiếu Permission của người dùng với quyền yêu cầu tại phương thức xử lý và cho phép thực thi. |
| **Alternative Flow** | `2a.` Access Token hết hạn và Client gọi `/api/auth/refresh` kèm Refresh Token hợp lệ trong Whitelist → Hệ thống thu hồi Refresh Token cũ, cấp cặp Access/Refresh Token mới (Token Rotation) và tiếp tục phiên làm việc. |
| **Exceptional Flow** | `2b.` Token thiếu, sai chữ ký, đã hết hạn hoặc đã nằm trong Blacklist → Hệ thống chặn yêu cầu và trả mã lỗi `1002 (UNAUTHENTICATED)` (HTTP 401).<br>`5a.` Người dùng đã xác thực nhưng không có Permission yêu cầu hoặc tài khoản vừa bị khóa → Hệ thống chặn yêu cầu và trả mã lỗi `1003 (ACCESS_DENIED)` (HTTP 403). |
| **Priority** | 1 (Critical) |

---

#### `AUTH-07` — Google Sign-In / Sign-Up (Đăng nhập / Đăng ký bằng Google)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `AUTH-07` |
| **UC Name** | Google Sign-In / Sign-Up |
| **Description** | Cho phép khách vãng lai hoặc người dùng hiện hữu đăng nhập/đăng ký nhanh bằng tài khoản Google thông qua Google Identity Services (GIS) và vào thẳng trang chủ (`/`). |
| **Actor** | GUEST / CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Hệ thống đã cấu hình hợp lệ `GOOGLE_CLIENT_ID`.<br>2. Tài khoản Google của người dùng có địa chỉ email đã được xác minh (`email_verified = true`). |
| **Post-condition** | 1. Nếu email chưa tồn tại: tài khoản mới được tạo với vai trò `CUSTOMER`, `auth_provider = 'GOOGLE'`, `password_hash = NULL`, `google_id = sub`.<br>2. Nếu email đã tồn tại (`LOCAL`): hệ thống tự động liên kết `google_id` và cập nhật `auth_provider = 'BOTH'`, giữ nguyên vai trò và dữ liệu cũ.<br>3. Hệ thống cấp cặp Access/Refresh Token (`LoginResponse`), lưu Refresh Token vào Redis Whitelist và điều hướng thẳng tới trang chủ (`/` hoặc `redirect`). |
| **Basic Flow** | 1. Người dùng mở trang **Đăng nhập (`/login`)** hoặc **Đăng ký (`/register`)** và nhấn nút **Tiếp tục với Google**.<br>2. Frontend tải Google Identity Services (GIS), mở hộp thoại chọn tài khoản Google và nhận về `id_token` (JWT).<br>3. Frontend gửi `POST /api/auth/google` kèm `{ "id_token": "..." }` tới Backend.<br>4. Backend xác thực chữ ký RS256 của `id_token` qua Google JWKS (`https://www.googleapis.com/oauth2/v3/certs`), kiểm tra `iss`, `aud` khớp `GOOGLE_CLIENT_ID`, `exp` và `email_verified = true`.<br>5. Backend tra cứu người dùng theo `google_id` hoặc `email` (`is_deleted = false`): tạo mới tài khoản `CUSTOMER` nếu chưa có hoặc liên kết `google_id` nếu đã có tài khoản cùng email.<br>6. Backend sinh cặp Access/Refresh Token nội bộ (Slim JWT + Redis Whitelist) và trả về `ApiResponse<LoginResponse>`.<br>7. Frontend lưu phiên đăng nhập vào `TokenService` & Signals, rồi chuyển thẳng người dùng về trang chủ (`/` hoặc `redirect`). |
| **Alternative Flow** | `5a.` Email đã tồn tại dưới dạng tài khoản `LOCAL` (`password_hash != null`) → Hệ thống giữ nguyên mật khẩu/vai trò cũ, gắn `google_id` và chuyển `auth_provider = 'BOTH'` để người dùng đăng nhập được bằng cả 2 cách. |
| **Exceptional Flow** | `4a.` `id_token` giả mạo, hết hạn, sai `aud` hoặc `email_verified = false` → Hệ thống từ chối và trả mã lỗi `1002 (UNAUTHENTICATED)`.<br>`5b.` Tài khoản tìm thấy đang bị vô hiệu hóa (`is_active = false`) → Hệ thống từ chối và trả mã lỗi `1008 (ACCOUNT_INACTIVE)`. |
| **Priority** | 1 (Critical) |

---

#### `PRO-01` — View Profile (Xem hồ sơ cá nhân)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `PRO-01` |
| **UC Name** | View Profile |
| **Description** | Cho phép người dùng đã đăng nhập xem thông tin hồ sơ cá nhân của chính mình. |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Người dùng đã đăng nhập và có quyền `PROFILE_READ_SELF`. |
| **Post-condition** | 1. Thông tin hồ sơ cá nhân (Email, Họ tên, Số điện thoại, Ảnh đại diện, Vai trò) được hiển thị chính xác. |
| **Basic Flow** | 1. Người dùng mở trang **Hồ sơ cá nhân**.<br>2. Hệ thống xác định định danh người dùng từ Token hiện tại.<br>3. Hệ thống truy vấn thông tin hồ sơ người dùng từ cơ sở dữ liệu.<br>4. Hệ thống hiển thị thông tin hồ sơ lên giao diện. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `3a.` Tài khoản không tồn tại hoặc đã bị xóa mềm → Hệ thống trả mã lỗi `1004` và kết thúc phiên đăng nhập. |
| **Priority** | 1 (Critical) |

---

#### `PRO-02` — Update Profile (Cập nhật hồ sơ & Ảnh đại diện)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `PRO-02` |
| **UC Name** | Update Profile |
| **Description** | Cho phép người dùng cập nhật thông tin cá nhân (Họ tên, Số điện thoại) và tải lên ảnh đại diện (Avatar) lưu trữ trên dịch vụ đám mây Cloudinary. |
| **Actor** | CUSTOMER / STAFF / ADMIN |
| **Pre-condition** | 1. Người dùng đã đăng nhập và có quyền `PROFILE_UPDATE_SELF`. |
| **Post-condition** | 1. Thông tin hồ sơ cá nhân hoặc đường dẫn ảnh đại diện (`avatar_url`) được cập nhật; người dùng không thể tự thay đổi Email, Role hoặc trạng thái tài khoản. |
| **Basic Flow** | 1. Người dùng chọn chức năng **Chỉnh sửa hồ sơ**.<br>2. Hệ thống hiển thị biểu mẫu với thông tin hiện tại.<br>3. Người dùng chỉnh sửa Họ tên, Số điện thoại và nhấn **Lưu thay đổi**.<br>4. Hệ thống kiểm tra tính hợp lệ của dữ liệu đầu vào.<br>5. Hệ thống lưu thông tin cập nhật vào cơ sở dữ liệu và trả về hồ sơ mới. |
| **Alternative Flow** | `3a.` Người dùng chọn tải lên file ảnh đại diện mới (`/api/profile/avatar`) → Hệ thống kiểm tra định dạng/dung lượng file ảnh, tải ảnh lên Cloudinary, nhận URL ảnh và cập nhật trường `avatar_url` cho người dùng.<br>`3b.` Người dùng hủy chỉnh sửa → Hệ thống giữ nguyên dữ liệu hiện tại. |
| **Exceptional Flow** | `4a.` Họ tên trống hoặc số điện thoại sai định dạng → Hệ thống từ chối lưu và hiển thị lỗi.<br>`3a.1.` File tải lên không phải định dạng ảnh hợp lệ hoặc vượt quá dung lượng cho phép → Hệ thống từ chối tải lên và thông báo lỗi. |
| **Priority** | 1 (Critical) |

---

### 3.2 Nhóm Quản lý Người dùng & Phân quyền (User Management & RBAC)

#### `USR-01` — View User List (Xem danh sách người dùng)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-01` |
| **UC Name** | View User List |
| **Description** | Cho phép ADMIN xem, tìm kiếm, lọc theo vai trò/trạng thái, sắp xếp và phân trang danh sách người dùng trong hệ thống. |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_READ`. |
| **Post-condition** | 1. Danh sách người dùng chưa bị xóa mềm (`is_deleted = false`) thỏa mãn tiêu chí truy vấn được hiển thị kèm thông tin phân trang. |
| **Basic Flow** | 1. ADMIN mở màn hình **Quản lý người dùng**.<br>2. Hệ thống kiểm tra quyền `USER_READ`.<br>3. Hệ thống truy vấn danh sách người dùng chưa xóa mềm theo trang mặc định.<br>4. Hệ thống hiển thị bảng danh sách gồm: Họ tên, Email, Số điện thoại, Vai trò, Trạng thái (`Active`/`Inactive`) và Ngày tạo. |
| **Alternative Flow** | `3a.` Tìm kiếm theo từ khóa (`keyword`: họ tên, email, số điện thoại).<br>`3b.` Lọc theo Vai trò (`role`: `ADMIN`, `STAFF`, `CUSTOMER`) và/hoặc Trạng thái (`status`: `ACTIVE`, `INACTIVE`).<br>`3c.` Sắp xếp theo tên hoặc ngày tạo; chuyển trang hoặc đổi kích thước trang (`page`, `size`). |
| **Exceptional Flow** | `2a.` Người dùng không có quyền `USER_READ` → Hệ thống từ chối truy cập (HTTP 403). |
| **Priority** | 1 (Critical) |

---

#### `USR-02` — View User Detail (Xem chi tiết người dùng)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-02` |
| **UC Name** | View User Detail |
| **Description** | Cho phép ADMIN xem thông tin chi tiết của một người dùng cụ thể. |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_READ_DETAIL`.<br>2. Người dùng cần xem tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Thông tin chi tiết của người dùng được hiển thị. |
| **Basic Flow** | 1. ADMIN chọn một người dùng từ danh sách.<br>2. Hệ thống kiểm tra quyền `USER_READ_DETAIL`.<br>3. Hệ thống truy vấn thông tin chi tiết người dùng theo `id`.<br>4. Hệ thống hiển thị đầy đủ thông tin tài khoản, vai trò và trạng thái. |
| **Alternative Flow** | Không có. |
| **Exceptional Flow** | `3a.` Không tìm thấy người dùng hoặc bản ghi đã bị xóa mềm → Hệ thống báo lỗi `1004 (RESOURCE_NOT_FOUND)`. |
| **Priority** | 2 (High) |

---

#### `USR-03` — Create User (Tạo mới người dùng)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-03` |
| **UC Name** | Create User |
| **Description** | Cho phép ADMIN tạo tài khoản người dùng mới và chỉ định vai trò (`CUSTOMER`, `STAFF` hoặc `ADMIN`). |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_CREATE`. |
| **Post-condition** | 1. Tài khoản người dùng mới được lưu vào cơ sở dữ liệu với vai trò được chọn và mật khẩu đã băm. |
| **Basic Flow** | 1. ADMIN chọn **Tạo người dùng mới**.<br>2. Hệ thống hiển thị biểu mẫu tạo người dùng gồm: Email, Mật khẩu, Họ tên, Số điện thoại và lựa chọn Vai trò (`Role`).<br>3. ADMIN nhập thông tin, chọn một Role cố định trong danh mục và gửi yêu cầu.<br>4. Hệ thống kiểm tra tính hợp lệ của dữ liệu, sự tồn tại của Role và tính duy nhất của Email.<br>5. Hệ thống băm mật khẩu, lưu người dùng mới và thông báo tạo thành công. |
| **Alternative Flow** | `3a.` ADMIN không chọn Role → Hệ thống áp dụng Role mặc định theo cấu hình biểu mẫu hoặc yêu cầu chọn rõ. |
| **Exceptional Flow** | `4a.` Email đã tồn tại trên một tài khoản chưa xóa mềm → Hệ thống từ chối tạo và trả lỗi `1005 (DUPLICATE_RESOURCE)`.<br>`4b.` Role không hợp lệ hoặc dữ liệu đầu vào sai định dạng → Hệ thống từ chối tạo và báo lỗi `1001 (VALIDATION_ERROR)`. |
| **Priority** | 2 (High) |

---

#### `USR-04` — Update User (Cập nhật người dùng, đổi Role & Bật/tắt Active)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-04` |
| **UC Name** | Update User |
| **Description** | Cho phép ADMIN cập nhật thông tin cá nhân của người dùng, thay đổi Role và bật/tắt trạng thái hoạt động (`is_active`). |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_UPDATE`.<br>2. Tài khoản mục tiêu tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Thông tin người dùng, Role và trạng thái `is_active` được cập nhật.<br>2. Nếu đổi Role hoặc khóa tài khoản (`is_active = false`), hệ thống xóa bộ nhớ đệm quyền hạn (`CachedAuthorities`) và thu hồi Refresh Token của người dùng đó. |
| **Basic Flow** | 1. ADMIN chọn **Chỉnh sửa** trên một người dùng.<br>2. Hệ thống hiển thị thông tin hiện tại gồm Họ tên, Số điện thoại, Role và công tắc trạng thái `Active/Inactive`.<br>3. ADMIN thay đổi thông tin, chọn lại Role và/hoặc bật/tắt công tắc `is_active`, sau đó nhấn **Lưu**.<br>4. Hệ thống kiểm tra quy tắc bảo vệ tài khoản quản trị (đảm bảo hệ thống luôn còn ít nhất 1 ADMIN đang hoạt động và ADMIN không tự khóa chính mình).<br>5. Hệ thống lưu thay đổi, làm mới bộ nhớ đệm phân quyền/phiên đăng nhập của người dùng bị ảnh hưởng và thông báo thành công. |
| **Alternative Flow** | `3a.` ADMIN chỉ bật/tắt nhanh trạng thái `Active/Inactive` → Hệ thống cập nhật cờ `is_active` và thu hồi phiên nếu chuyển sang `Inactive`. |
| **Exceptional Flow** | `4a.` ADMIN tự khóa tài khoản của chính mình hoặc hạ quyền/khóa ADMIN cuối cùng trong hệ thống → Hệ thống từ chối thao tác và trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`.<br>`4b.` Dữ liệu cập nhật không hợp lệ → Hệ thống từ chối lưu. |
| **Priority** | 2 (High) |

---

#### `USR-05` — Soft Delete User (Xóa mềm người dùng)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-05` |
| **UC Name** | Soft Delete User |
| **Description** | Cho phép ADMIN xóa mềm tài khoản có vai trò `STAFF` hoặc `CUSTOMER`. Hệ thống cấm xóa mềm tài khoản có vai trò `ADMIN`. |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_DELETE`.<br>2. Tài khoản mục tiêu tồn tại, chưa bị xóa mềm và không mang vai trò `ADMIN`. |
| **Post-condition** | 1. Tài khoản được đánh dấu `is_deleted = true`, `is_active = false`, ghi nhận `deleted_at` và bị thu hồi toàn bộ phiên đăng nhập. |
| **Basic Flow** | 1. ADMIN chọn thao tác **Xóa** trên một người dùng.<br>2. Hệ thống hiển thị hộp thoại xác nhận xóa.<br>3. ADMIN xác nhận xóa.<br>4. Hệ thống kiểm tra quyền `USER_DELETE`, kiểm tra tài khoản mục tiêu không phải là chính người thực hiện và không có vai trò `ADMIN`.<br>5. Hệ thống cập nhật `is_deleted = true`, `is_active = false`, ghi nhận `deleted_at` và xóa Refresh Token/Cache của tài khoản.<br>6. Hệ thống thông báo xóa thành công. |
| **Alternative Flow** | `3a.` ADMIN hủy thao tác tại hộp thoại xác nhận → Hệ thống giữ nguyên dữ liệu. |
| **Exceptional Flow** | `4a.` Tài khoản mục tiêu có vai trò `ADMIN` (kể cả chính mình) → Hệ thống từ chối xóa và trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`.<br>`4b.` Người dùng không tồn tại hoặc đã bị xóa mềm → Hệ thống trả lỗi `1004`. |
| **Priority** | 2 (High) |

---

#### `USR-06` — Reset User Password (Đặt lại mật khẩu người dùng bởi Admin)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `USR-06` |
| **UC Name** | Reset User Password |
| **Description** | Cho phép ADMIN đặt lại mật khẩu của một người dùng bất kỳ và nhận mật khẩu tạm thời ngẫu nhiên để bàn giao cho người dùng. |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `USER_UPDATE`.<br>2. Người dùng mục tiêu tồn tại và chưa bị xóa mềm. |
| **Post-condition** | 1. Mật khẩu của người dùng được cập nhật bằng mã băm của mật khẩu tạm thời mới; toàn bộ Refresh Token cũ của người dùng đó bị thu hồi. |
| **Basic Flow** | 1. ADMIN chọn chức năng **Đặt lại mật khẩu** trên chi tiết/danh sách một người dùng.<br>2. Hệ thống yêu cầu ADMIN xác nhận thao tác.<br>3. ADMIN xác nhận.<br>4. Hệ thống sinh mật khẩu tạm thời ngẫu nhiên đúng chuẩn bảo mật, băm bằng BCrypt, cập nhật cho người dùng và thu hồi phiên đăng nhập cũ.<br>5. Hệ thống hiển thị mật khẩu tạm thời một lần duy nhất để ADMIN sao chép gửi cho người dùng. |
| **Alternative Flow** | `2a.` ADMIN hủy xác nhận → Không thay đổi mật khẩu. |
| **Exceptional Flow** | `4a.` Người dùng không tồn tại hoặc đã bị xóa mềm → Hệ thống trả lỗi `1004`. |
| **Priority** | 3 (Medium) |

---

#### `RBAC-01` — View Role & `RBAC-02` — View Permission (Xem Vai trò & Danh mục Quyền)

| Hạng mục | Nội dung đặc tả (`RBAC-01` & `RBAC-02`) |
| :--- | :--- |
| **UC ID** | `RBAC-01`, `RBAC-02` |
| **UC Name** | View Role (`RBAC-01`) / View Permission (`RBAC-02`) |
| **Description** | Cho phép ADMIN xem danh sách 3 vai trò cố định (`ADMIN`, `STAFF`, `CUSTOMER`) và tra cứu danh mục quyền hạn (Permission Catalog) chỉ đọc được phân nhóm theo từng module nghiệp vụ. |
| **Actor** | ADMIN |
| **Pre-condition** | 1. ADMIN đã đăng nhập và có quyền `ROLE_READ`. |
| **Post-condition** | 1. Danh mục Role cố định và danh sách Permission (lọc theo `module`, `keyword`) được hiển thị chính xác ở chế độ chỉ đọc (Read-only). |
| **Basic Flow** | 1. ADMIN mở màn hình **Quản lý Vai trò (`RBAC-01`)** hoặc **Danh mục Quyền hạn (`RBAC-02`)**.<br>2. Hệ thống kiểm tra quyền `ROLE_READ`.<br>3. Hệ thống truy vấn danh sách `roles` hoặc `permissions`.<br>4. Hệ thống hiển thị danh sách lên giao diện. |
| **Alternative Flow** | `3a.` Trong `RBAC-02`, ADMIN tìm kiếm theo mã/mô tả quyền (`keyword`) hoặc lọc theo phân hệ (`module`: `AUTH`, `USER`, `AIRLINE`, `FLIGHT`, `BOOKING`, ...). |
| **Exceptional Flow** | `2a.` Không có quyền `ROLE_READ` → Hệ thống từ chối truy cập (HTTP 403). |
| **Priority** | 2 (High) |

---

### 3.3 Nhóm Dữ liệu Nền Hạ tầng Bay (Airline, City, Airport, Aircraft, Seat Type, Seat Configuration)

#### Khuôn mẫu CRUD Danh mục chuẩn (`AIR-01..05`, `CITY-01..05`, `APT-01..05`, `AC-01..05`, `STYPE-01..05`)

> Các phân hệ Danh mục nền bao gồm: **Hãng hàng không (`airlines`)**, **Thành phố (`cities`)**, **Sân bay (`airports`)**, **Tàu bay (`aircrafts`)** và **Loại ghế (`seat_types`)** chia sẻ cùng khuôn mẫu kiến trúc Template Method (Xem danh sách, Xem chi tiết, Tạo mới, Cập nhật kèm Bật/Tắt trạng thái `is_active` đơn lẻ hoặc hàng loạt, Xóa mềm đơn lẻ hoặc hàng loạt). Dưới đây đặc tả chi tiết từng nhóm và các quy tắc ràng buộc riêng biệt.

##### A. Quản lý Hãng hàng không (`AIR-01` đến `AIR-05`)

| Mã UC | Tên UC & Actor | Luồng sự kiện & Quy tắc đặc thù |
| :--- | :--- | :--- |
| `AIR-01` | **View Airline List**<br>*(GUEST / CUSTOMER / STAFF / ADMIN)* | **Basic Flow:** 1. Actor mở danh sách Hãng bay. 2. Hệ thống kiểm tra vùng truy cập (`/api/public/airlines` chỉ trả bản ghi `is_active = true`; `/api/admin/airlines` yêu cầu `AIRLINE_READ` và trả cả `INACTIVE`). 3. Hệ thống trả danh sách phân trang.<br>**Alternative Flow:** `2a.` Tìm kiếm theo mã IATA (`airline_code`) hoặc tên hãng (`airline_name`); lọc theo quốc gia (`country`) và trạng thái (`is_active`). |
| `AIR-02` | **Create Airline**<br>*(ADMIN — `AIRLINE_CREATE`)* | **Basic Flow:** 1. ADMIN mở form Tạo hãng bay. 2. Nhập `airline_code` (duy nhất), `airline_name`, `country`, `logo_url`. 3. Hệ thống validate và kiểm tra trùng `airline_code`. 4. Lưu bản ghi mới (`is_active = true`).<br>**Exceptional Flow:** `3a.` Trùng `airline_code` → Báo lỗi `1005`. |
| `AIR-03` | **Update Airline**<br>*(ADMIN — `AIRLINE_UPDATE`)* | **Basic Flow:** 1. ADMIN chọn hãng bay cần sửa. 2. Cập nhật tên, quốc gia, logo và/hoặc bật/tắt `is_active` (hỗ trợ cả thao tác bật/tắt hàng loạt tối đa 100 bản ghi qua `/bulk`). 3. Hệ thống validate và lưu thay đổi. |
| `AIR-04` | **Soft Delete Airline**<br>*(ADMIN — `AIRLINE_DELETE`)* | **Basic Flow:** 1. ADMIN chọn xóa hãng bay (đơn lẻ hoặc hàng loạt) và xác nhận. 2. Hệ thống kiểm tra ràng buộc dữ liệu. 3. Đánh dấu `is_deleted = true`, `is_active = false`, ghi `deleted_at`. |
| `AIR-05` | **View Airline Detail**<br>*(GUEST / CUSTOMER / STAFF / ADMIN)* | **Basic Flow:** 1. Actor chọn xem chi tiết một hãng bay theo `id`. 2. Hệ thống trả về thông tin chi tiết (vùng public chỉ trả khi `is_active = true` và `is_deleted = false`). |

##### B. Quản lý Thành phố (`CITY-01` đến `CITY-05`) & Sân bay (`APT-01` đến `APT-05`)

| Mã UC | Tên UC & Actor | Luồng sự kiện & Quy tắc đặc thù |
| :--- | :--- | :--- |
| `CITY-01..05` | **City Management**<br>*(Public Read / ADMIN CRUD: `CITY_*`)* | - **Dữ liệu quản lý:** `city_code` (duy nhất), `city_name`, `country`, `image_url`, `is_active`.<br>- **View List (`CITY-01`) & Detail (`CITY-05`):** Hỗ trợ tìm theo mã/tên thành phố, lọc theo quốc gia và trạng thái.<br>- **Create (`CITY-02`), Update/Toggle (`CITY-03`), Soft Delete (`CITY-04`):** Kiểm tra tính duy nhất của `city_code`; hỗ trợ thao tác hàng loạt (`/api/admin/cities/bulk`). |
| `APT-01..05` | **Airport Management**<br>*(Public Read / ADMIN CRUD: `AIRPORT_*`)* | - **Dữ liệu quản lý:** `airport_code` (mã IATA duy nhất, ví dụ `HAN`, `SGN`), `airport_name`, `city_id` (liên kết bắt buộc tới bảng `cities`), `latitude`, `longitude`, `is_active`.<br>- **Ràng buộc (`APT-02`, `APT-03`):** `city_id` bắt buộc phải tham chiếu tới một Thành phố tồn tại và chưa bị xóa mềm. Nếu `city_id` không tồn tại → Trả lỗi `1004`.<br>- **View List (`APT-01`):** Hỗ trợ lọc sân bay theo `city_id`, tìm kiếm theo mã IATA hoặc tên sân bay. |

##### C. Quản lý Tàu bay (`AC-01` đến `AC-05`)

| Mã UC | Tên UC & Actor | Luồng sự kiện & Quy tắc đặc thù |
| :--- | :--- | :--- |
| `AC-01` | **View Aircraft List**<br>*(STAFF / ADMIN — `AIRCRAFT_READ`)* | **Basic Flow:** 1. Actor mở danh sách Tàu bay trong khu vực quản trị (không có API public cho khách). 2. Hệ thống kiểm tra quyền `AIRCRAFT_READ`. 3. Hiển thị danh sách gồm `aircraft_code`, `model`, `manufacturer`, `seat_capacity`, `aisle_after`, `is_active`. |
| `AC-02` | **Create Aircraft**<br>*(ADMIN — `AIRCRAFT_CREATE`)* | **Basic Flow:** 1. ADMIN nhập `aircraft_code` (duy nhất), `model`, `manufacturer`, `seat_capacity` (> 0) và `aisle_after` (ký hiệu cột trước lối đi theo biểu thức chính quy `^[A-Z](,[A-Z])*$`, ví dụ `C` hoặc `C,F`). 2. Hệ thống validate và lưu tàu bay mới. |
| `AC-03` | **Update Aircraft**<br>*(ADMIN — `AIRCRAFT_UPDATE`)* | **Basic Flow:** 1. ADMIN cập nhật thông số tàu bay hoặc bật/tắt `is_active`. 2. Hệ thống validate định dạng `aisle_after`, `seat_capacity > 0` và lưu thay đổi. |
| `AC-04` | **Soft Delete Aircraft**<br>*(ADMIN — `AIRCRAFT_DELETE`)* | **Basic Flow:** 1. ADMIN xác nhận xóa mềm tàu bay. 2. Hệ thống đánh dấu `is_deleted = true`, `is_active = false`, `deleted_at = now()`. |
| `AC-05` | **View Aircraft Detail**<br>*(STAFF / ADMIN — `AIRCRAFT_READ_DETAIL`)* | **Basic Flow:** 1. Actor chọn xem chi tiết tàu bay theo `id`. 2. Hệ thống hiển thị thông tin tàu bay và trạng thái cấu hình sơ đồ ghế. |

##### D. Quản lý Loại ghế (`STYPE-01` đến `STYPE-05`)

| Mã UC | Tên UC & Actor | Luồng sự kiện & Quy tắc đặc thù |
| :--- | :--- | :--- |
| `STYPE-01` | **View Seat Type List**<br>*(STAFF / ADMIN — `SEAT_CONFIG_READ`)* | **Basic Flow:** 1. Actor mở danh mục Loại ghế (`/api/admin/seat-types`). 2. Hệ thống trả danh sách loại ghế gồm: `seat_type_code`, `seat_type_name`, `seat_class` (`ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`), `surcharge` (phụ thu mặc định VND ≥ 0), `color_hex` (`#RRGGBB`) và `is_active`. |
| `STYPE-02` | **View Seat Type Detail**<br>*(STAFF / ADMIN — `SEAT_CONFIG_READ_DETAIL`)* | **Basic Flow:** 1. Actor chọn một loại ghế theo `id`. 2. Hệ thống trả thông tin chi tiết loại ghế. |
| `STYPE-03` | **Create Seat Type**<br>*(ADMIN — `SEAT_CONFIG_CREATE`)* | **Basic Flow:** 1. ADMIN nhập mã loại ghế (`seat_type_code` duy nhất trong các bản ghi chưa xóa mềm), tên loại ghế, khoang ghế (`seat_class`), mức phụ thu (`surcharge ≥ 0`) và màu hiển thị (`color_hex`). 2. Hệ thống kiểm tra trùng mã và lưu bản ghi mới. |
| `STYPE-04` | **Update Seat Type**<br>*(ADMIN — `SEAT_CONFIG_UPDATE`)* | **Basic Flow:** 1. ADMIN cập nhật tên, khoang ghế, mức phụ thu, mã màu hoặc bật/tắt `is_active`. 2. Hệ thống validate và lưu cập nhật. |
| `STYPE-05` | **Soft Delete Seat Type**<br>*(ADMIN — `SEAT_CONFIG_DELETE`)* | **Basic Flow:** 1. ADMIN chọn xóa mềm một loại ghế. 2. Hệ thống kiểm tra xem loại ghế có đang được tham chiếu trong bảng `aircraft_seats` hay không. 3. Nếu chưa được sử dụng, hệ thống đánh dấu `is_deleted = true`, `deleted_at = now()`.<br>**Exceptional Flow:** `2a.` Loại ghế đang được sử dụng trong sơ đồ ghế của bất kỳ tàu bay nào (`aircraft_seats`) → Hệ thống **chặn xóa mềm**, trả lỗi `1006 (BUSINESS_RULE_VIOLATION)` và hướng dẫn ADMIN chỉ tắt trạng thái `is_active = false`. |

---

#### `SEAT-01` — Manage Seat Configuration (Quản lý sơ đồ ghế tàu bay)

| Hạng mục | Nội dung đặc tả |
| :--- | :--- |
| **UC ID** | `SEAT-01` |
| **UC Name** | Manage Seat Configuration |
| **Description** | Cho phép ADMIN xem và lưu (thay thế toàn bộ trong một giao dịch) sơ đồ ghế vật lý (`aircraft_seats`) của một tàu bay theo từng hàng (`seat_row`), cột (`seat_column`) và loại ghế (`seat_type_id`). |
| **Actor** | ADMIN (Xem sơ đồ: STAFF / ADMIN có `SEAT_CONFIG_READ_DETAIL`; Lưu sơ đồ: ADMIN có `SEAT_CONFIG_UPDATE`) |
| **Pre-condition** | 1. Tàu bay (`aircraft_id`) tồn tại và chưa bị xóa mềm.<br>2. Các loại ghế (`seat_type_id`) được chọn đều tồn tại, chưa xóa mềm và đang `is_active = true`. |
| **Post-condition** | 1. Toàn bộ danh sách ghế của tàu bay được lưu đồng bộ trong bảng `aircraft_seats` với tổng số ghế bằng đúng `aircrafts.seat_capacity`. |
| **Basic Flow** | 1. ADMIN chọn một tàu bay và mở chức năng **Cấu hình sơ đồ ghế** (`GET /api/admin/aircrafts/{id}/seat-map`).<br>2. Hệ thống hiển thị thông tin tàu bay (`seat_capacity`, `aisle_after`) và lưới ghế hiện tại.<br>3. ADMIN thiết lập hoặc chỉnh sửa danh sách ghế (hàng, cột, loại ghế) và nhấn **Lưu sơ đồ ghế** (`PUT /api/admin/aircrafts/{id}/seat-map`).<br>4. Hệ thống kiểm tra các ràng buộc toàn vẹn:<br>   - Tàu bay chưa có bất kỳ ghế chuyến bay (`flight_seats`) nào tham chiếu tới sơ đồ hiện tại.<br>   - Không có hai ghế trùng cặp `(seat_row, seat_column)` trong cùng yêu cầu.<br>   - Tổng số ghế gửi lên bằng chính xác `aircraft.seat_capacity`.<br>   - Mọi `seat_type_id` đều tồn tại và đang `is_active = true`.<br>5. Hệ thống xóa sơ đồ ghế cũ (nếu có) và ghi toàn bộ danh sách ghế mới trong cùng một Transaction.<br>6. Hệ thống trả về sơ đồ ghế mới được nhóm theo từng hàng và thông báo lưu thành công. |
| **Alternative Flow** | `3a.` ADMIN hủy thao tác chỉnh sửa → Hệ thống giữ nguyên sơ đồ ghế hiện tại. |
| **Exceptional Flow** | `4a.` Tàu bay đã được sinh tồn ghế (`flight_seats`) cho ít nhất một chuyến bay → Hệ thống từ chối ghi đè sơ đồ ghế và trả lỗi `1006`.<br>`4b.` Tổng số ghế không khớp `seat_capacity` hoặc có vị trí `(seat_row, seat_column)` bị trùng → Hệ thống rollback và trả lỗi `1006`.<br>`4c.` Có ghế gắn với `seat_type_id` không tồn tại hoặc đang `INACTIVE` → Hệ thống từ chối lưu. |
| **Priority** | 1 (Critical) |

---

### 3.4 Nhóm Khuyến mãi, Voucher & Tin tức (Promotion, Voucher & News)

#### `PROMO-01` đến `PROMO-05` — Quản lý Chương trình Khuyến mãi Tự động (Promotion)

| Hạng mục | Nội dung đặc tả (`PROMO-01` .. `PROMO-05`) |
| :--- | :--- |
| **UC ID** | `PROMO-01` (View List), `PROMO-02` (Create), `PROMO-03` (Update & Toggle Active), `PROMO-04` (Soft Delete), `PROMO-05` (View Detail) |
| **Description** | Quản lý các chương trình khuyến mãi giảm giá tự động trực tiếp trên từng dòng vé (`ADULT`, `CHILD`) theo khoảng thời gian, loại hành trình (`ANY`, `ONE_WAY`, `ROUND_TRIP`), phạm vi áp dụng (`promotion_scopes`: `AIRLINE`, `FARE_CLASS`, `ROUTE`, `FLIGHT`) và danh sách chuyến bay loại trừ (`promotion_excluded_flights`). |
| **Actor** | - Xem công khai (`PROMO-01`, `PROMO-05` qua `/api/public/promotions`): GUEST / CUSTOMER<br>- Xem quản trị (`PROMO-01`, `PROMO-05` qua `/api/admin/promotions`): STAFF / ADMIN (`PROMOTION_READ`, `PROMOTION_READ_DETAIL`)<br>- Tạo / Sửa / Xóa (`PROMO-02`, `PROMO-03`, `PROMO-04`): ADMIN (`PROMOTION_CREATE`, `PROMOTION_UPDATE`, `PROMOTION_DELETE`) |
| **Pre-condition** | 1. Các thực thể tham chiếu trong phạm vi (`airline_id`, `fare_class_id`, `departure_airport_id`, `arrival_airport_id`, `flight_id`) phải tồn tại. |
| **Post-condition** | 1. Bản ghi `promotions` cùng các bản ghi con `promotion_scopes` và `promotion_excluded_flights` được lưu nhất quán trong một Transaction. |
| **Basic Flow** | 1. **Xem danh sách (`PROMO-01`) & Chi tiết (`PROMO-05`):** Khách xem danh sách khuyến mãi đang hoạt động và còn hạn; Quản trị viên lọc theo `is_active`, `discount_type` (`PERCENT`/`AMOUNT`), `applicable_trip_type` và từ khóa.<br>2. **Tạo mới (`PROMO-02`):** ADMIN nhập mã `promotion_code` (duy nhất), tên, kiểu giảm (`PERCENT` ≤ 100 hoặc `AMOUNT`), giá trị giảm, trần giảm tối đa (`max_discount_amount`), giá vé tối thiểu (`min_fare_amount`), loại hành trình, ngày bắt đầu/kết thúc, ảnh, nhãn badge, danh sách phạm vi (`scopes`) và danh sách chuyến bay loại trừ (`excluded_flight_ids`). Hệ thống validate và lưu toàn bộ.<br>3. **Cập nhật (`PROMO-03`):** ADMIN sửa thông tin, thay thế danh sách `scopes` / `excluded_flight_ids` hoặc bật/tắt `is_active`.<br>4. **Xóa mềm (`PROMO-04`):** ADMIN xác nhận xóa mềm → Hệ thống đánh dấu `is_deleted = true`, `is_active = false`, `deleted_at = now()`. |
| **Alternative Flow** | `2a.` ADMIN không khai báo dòng nào trong `scopes` → Hệ thống hiểu khuyến mãi áp dụng cho tất cả chuyến bay (trừ các chuyến trong `excluded_flight_ids`). |
| **Exceptional Flow** | `2b.` `end_date < start_date`, hoặc `discount_type = PERCENT` nhưng `discount_value > 100`, hoặc dòng `scope` thiếu khóa ngoại tương ứng với `target_type` → Hệ thống từ chối và báo lỗi `1001`/`1006`.<br>`2c.` Mã `promotion_code` bị trùng → Báo lỗi `1005`. |
| **Priority** | 2 (High) |

---

#### `VOU-01` đến `VOU-07` — Quản lý Voucher & Ví Voucher Khách hàng

| Hạng mục | Nội dung đặc tả (`VOU-01` .. `VOU-07`) |
| :--- | :--- |
| **UC ID** | `VOU-01` (View My Vouchers), `VOU-02` (Create Voucher), `VOU-03` (Update Voucher), `VOU-04` (Soft Delete Voucher), `VOU-05` (View My Voucher Detail), `VOU-06` (Claim Global Voucher), `VOU-07` (Assign Voucher to Users) |
| **Description** | Quản lý vòng đời Voucher giảm giá trên tổng đơn đặt vé. Hệ thống không yêu cầu khách gõ mã thủ công lúc thanh toán mà hoạt động theo cơ chế **Ví Voucher (`user_vouchers`)** với 2 kênh phân phối:<br>- `GLOBAL`: Hiển thị trên Kho Voucher (`/api/voucher-store`) để khách tự nhận (`Claim`) vào ví trong giới hạn `claim_limit`.<br>- `ASSIGNED`: ADMIN phát tặng trực tiếp vào ví của danh sách khách hàng chỉ định. |
| **Actor** | - ADMIN: `VOU-02`, `VOU-03`, `VOU-04`, `VOU-07` (và xem danh sách/chi tiết quản trị)<br>- STAFF: Xem danh sách/chi tiết quản trị (`VOUCHER_READ`, `VOUCHER_READ_DETAIL`)<br>- CUSTOMER: `VOU-01`, `VOU-05`, `VOU-06` |
| **Pre-condition** | 1. Actor đã đăng nhập và có Permission tương ứng (`VOUCHER_CREATE`, `VOUCHER_UPDATE`, `VOUCHER_DELETE`, `VOUCHER_READ`, `VOUCHER_CLAIM`). |
| **Post-condition** | 1. Định nghĩa `vouchers` (kèm `voucher_scopes`, `voucher_excluded_flights`) hoặc bản ghi ví `user_vouchers` được tạo/cập nhật chính xác.<br>2. Khi ADMIN tặng voucher (`VOU-07`), hệ thống tự động phát thông báo In-app (`VOUCHER_ASSIGNED`) cho khách hàng nhận được. |
| **Basic Flow** | 1. **Tạo & Cập nhật Voucher (`VOU-02`, `VOU-03`):** ADMIN nhập `voucher_code`, `voucher_name`, `distribution_type` (`GLOBAL`/`ASSIGNED`), `discount_type`, `discount_value`, `max_discount_amount`, `min_order_amount`, `applicable_trip_type`, `start_date`, `end_date`, `claim_limit` (với `GLOBAL`), phạm vi `scopes` và `excluded_flight_ids`, hoặc bật/tắt `is_active`.<br>2. **Xóa mềm Voucher (`VOU-04`):** ADMIN xóa mềm voucher (`is_deleted = true`, `is_active = false`).<br>3. **Khách nhận Voucher từ Kho (`VOU-06`):** CUSTOMER mở Kho Voucher (`GET /api/voucher-store`), chọn **Nhận voucher** (`POST /api/vouchers/{id}/claim`). Hệ thống thực hiện cập nhật nguyên tử tăng `claimed_count` (đảm bảo `claimed_count < claim_limit`), tạo bản ghi `user_vouchers` với `status = AVAILABLE`, `source = CLAIMED`.<br>4. **Admin tặng Voucher (`VOU-07`):** ADMIN chọn một voucher loại `ASSIGNED` và gửi danh sách `user_ids` (`POST /api/admin/vouchers/{id}/assign`). Hệ thống tạo các bản ghi `user_vouchers` (`status = AVAILABLE`, `source = GIFTED`), bỏ qua người dùng đã có voucher đó và gửi thông báo `VOUCHER_ASSIGNED`.<br>5. **Xem Ví Voucher của tôi (`VOU-01`, `VOU-05`):** CUSTOMER xem danh sách và chi tiết các voucher trong ví (`GET /api/my-vouchers`, `GET /api/my-vouchers/{id}`), lọc theo trạng thái (`AVAILABLE`, `RESERVED`, `USED`, `EXPIRED`). |
| **Alternative Flow** | `4a.` Một số `user_id` trong danh sách tặng đã nhận voucher này trước đó → Hệ thống chỉ tặng cho những người dùng chưa có và trả về số lượng phát tặng thực tế. |
| **Exceptional Flow** | `3a.` Voucher đã hết lượt nhận (`claimed_count >= claim_limit`), hết hạn, không phải loại `GLOBAL` hoặc khách đã nhận trước đó → Hệ thống từ chối và trả lỗi `1006`/`1005`.<br>`5a.` CUSTOMER cố tình truy cập `user_voucher` của người dùng khác → Hệ thống chặn truy cập (chống IDOR) và trả lỗi `1003`/`1004`. |
| **Priority** | 2 (High) |

---

#### `NEWS-CAT-01` đến `NEWS-CAT-05` — Quản lý Chuyên mục Tin tức (News Category)

| Hạng mục | Nội dung đặc tả (`NEWS-CAT-01` .. `NEWS-CAT-05`) |
| :--- | :--- |
| **UC ID** | `NEWS-CAT-01` (View List), `NEWS-CAT-02` (View Detail), `NEWS-CAT-03` (Create), `NEWS-CAT-04` (Update & Toggle Active), `NEWS-CAT-05` (Soft Delete) |
| **Description** | Quản lý danh mục chuyên mục tin tức (`news_categories`) để phân loại bài viết. |
| **Actor** | - Xem công khai (`NEWS-CAT-01` qua `/api/public/news-categories`): GUEST / CUSTOMER<br>- Quản trị (`NEWS-CAT-01..05` qua `/api/admin/news-categories`): ADMIN (`NEWS_CATEGORY_*`), STAFF (`NEWS_CATEGORY_READ`, `NEWS_CATEGORY_READ_DETAIL`) |
| **Pre-condition** | 1. Actor có quyền truy cập tương ứng. |
| **Post-condition** | 1. Chuyên mục tin tức được tạo, cập nhật hoặc xóa mềm hợp lệ. |
| **Basic Flow** | 1. **Xem danh sách (`NEWS-CAT-01`) & Chi tiết (`NEWS-CAT-02`):** Truy vấn danh sách chuyên mục chưa xóa mềm.<br>2. **Tạo mới (`NEWS-CAT-03`) & Cập nhật (`NEWS-CAT-04`):** ADMIN nhập/sửa `name` (duy nhất), `description` và trạng thái `is_active`.<br>3. **Xóa mềm (`NEWS-CAT-05`):** ADMIN yêu cầu xóa mềm chuyên mục. Hệ thống kiểm tra chuyên mục không còn bài viết nào đang liên kết trong `news_category_mapping`, sau đó đánh dấu `is_deleted = true`, `deleted_at = now()`. |
| **Alternative Flow** | `1a.` Tìm kiếm chuyên mục theo tên (`keyword`), phân trang. |
| **Exceptional Flow** | `2a.` Tên chuyên mục bị trùng → Báo lỗi `1005`.<br>`3a.` Chuyên mục đang được gắn với ít nhất một bài viết chưa xóa mềm → Hệ thống **chặn xóa mềm** và trả lỗi `1006 (BUSINESS_RULE_VIOLATION)`. |
| **Priority** | 2 (High) |

---

#### `NEWS-01` đến `NEWS-07` — Quản lý Bài viết Tin tức (News)

| Hạng mục | Nội dung đặc tả (`NEWS-01` .. `NEWS-07`) |
| :--- | :--- |
| **UC ID** | `NEWS-01` (View List), `NEWS-02` (Create), `NEWS-03` (Update), `NEWS-04` (Publish), `NEWS-05` (Unpublish), `NEWS-06` (Soft Delete), `NEWS-07` (View Detail) |
| **Description** | Quản lý bài viết tin tức, cẩm nang bay và truyền thông khuyến mãi theo vòng đời trạng thái `DRAFT` → `PUBLISHED` ↔ `UNPUBLISHED`. Nội dung HTML của bài viết được làm sạch (Sanitize) bằng `jsoup` để chống tấn công XSS. |
| **Actor** | - Xem bài viết đã xuất bản (`NEWS-01`, `NEWS-07` qua `/api/public/news`): GUEST / CUSTOMER<br>- Xem quản trị (`NEWS-01`, `NEWS-07` qua `/api/admin/news`): STAFF / ADMIN (`NEWS_READ`, `NEWS_READ_DETAIL`)<br>- Tạo, Sửa, Publish, Unpublish, Xóa (`NEWS-02..06`): ADMIN (`NEWS_CREATE`, `NEWS_UPDATE`, `NEWS_PUBLISH`, `NEWS_UNPUBLISH`, `NEWS_DELETE`) |
| **Pre-condition** | 1. Khi thực hiện Publish (`NEWS-04`), bài viết bắt buộc phải được gán ít nhất 1 chuyên mục tin tức hợp lệ. |
| **Post-condition** | 1. Nội dung HTML được làm sạch mã độc trước khi lưu vào bảng `news_items`.<br>2. Chỉ các bài viết có `status = PUBLISHED` và `is_deleted = false` mới hiển thị trên giao diện khách hàng. |
| **Basic Flow** | 1. **Xem danh sách (`NEWS-01`) & Chi tiết (`NEWS-07`):** Khách hàng chỉ xem các bài viết `PUBLISHED` (lọc theo `category_id`, tìm theo tiêu đề). Quản trị viên xem toàn bộ bài viết (`DRAFT`, `PUBLISHED`, `UNPUBLISHED`).<br>2. **Tạo bài viết (`NEWS-02`):** ADMIN nhập `title`, `content` (HTML), `thumbnail_url` và danh sách `category_ids` (tùy chọn). Hệ thống làm sạch HTML bằng `jsoup`, lưu bài viết ở trạng thái `status = DRAFT` và lưu bảng trung gian `news_category_mapping`.<br>3. **Cập nhật bài viết (`NEWS-03`):** ADMIN chỉnh sửa tiêu đề, nội dung HTML, ảnh đại diện và danh sách chuyên mục liên kết.<br>4. **Xuất bản bài viết (`NEWS-04`):** ADMIN chọn **Publish** (`POST /api/admin/news/{id}/publish`). Hệ thống kiểm tra bài viết đã có ít nhất 1 chuyên mục, chuyển `status = PUBLISHED` và ghi nhận `published_at = now()`.<br>5. **Ngừng xuất bản (`NEWS-05`):** ADMIN chọn **Unpublish** (`POST /api/admin/news/{id}/unpublish`) trên bài viết đang `PUBLISHED`. Hệ thống chuyển `status = UNPUBLISHED`.<br>6. **Xóa mềm (`NEWS-06`):** ADMIN xác nhận xóa bài viết → Hệ thống đánh dấu `is_deleted = true`, `deleted_at = now()`. |
| **Alternative Flow** | `2a.` ADMIN tạo bài viết nháp (`DRAFT`) mà chưa chọn chuyên mục nào → Hệ thống vẫn cho phép lưu bản nháp. |
| **Exceptional Flow** | `4a.` ADMIN nhấn Publish khi bài viết chưa được gán chuyên mục nào → Hệ thống từ chối Publish và trả lỗi `1006` yêu cầu gán ít nhất 1 chuyên mục.<br>`1a.` Khách hàng truy cập chi tiết một bài viết đang ở trạng thái `DRAFT` hoặc `UNPUBLISHED` qua API public → Hệ thống trả mã lỗi `1004 (RESOURCE_NOT_FOUND)`. |
| **Priority** | 2 (High) |

---

## 4. Tổng hợp Quy tắc Nghiệp vụ Phase 1 (Business Rules)

| Mã quy tắc | Nội dung quy tắc |
| :--- | :--- |
| `BR-AUTH-01` | Mọi API thuộc vùng quản trị (`/api/admin/**`) và vùng cá nhân (`/api/**` trừ `/api/auth/login`, `/register`, `/refresh`, `/password-reset/**`) bắt buộc xác thực JWT và kiểm tra Permission từ bộ nhớ đệm RBAC. |
| `BR-AUTH-02` | Người dùng chỉ được phép xem, sửa hồ sơ và đổi mật khẩu của chính mình (`_SELF`). |
| `BR-RBAC-01` | Hệ thống sử dụng 3 Role cố định (`ADMIN`, `STAFF`, `CUSTOMER`). `STAFF` không có quyền quản lý người dùng (`USER_*`) và không có quyền xem/quản lý phân quyền (`ROLE_READ`). |
| `BR-USER-01` | Không cho phép xóa mềm tài khoản mang vai trò `ADMIN` (kể cả tự xóa chính mình); hệ thống luôn bảo toàn tối thiểu 1 tài khoản `ADMIN` đang hoạt động. |
| `BR-DATA-01` | Cờ `is_active` điều khiển trạng thái Bật/Tắt sử dụng danh mục; cờ `is_deleted` và `deleted_at` điều khiển Xóa mềm. Mọi truy vấn danh sách đều lọc `is_deleted = false`. |
| `BR-SEAT-01` | Không cho phép xóa mềm Loại ghế (`seat_types`) đang được sử dụng trong sơ đồ ghế máy bay (`aircraft_seats`). |
| `BR-SEAT-02` | Lưu sơ đồ ghế máy bay (`aircraft_seats`) thực hiện thay thế nguyên tử trong 1 giao dịch; tổng số ghế phải bằng đúng `aircrafts.seat_capacity` và chỉ cho phép sửa khi máy bay chưa phát sinh `flight_seats`. |
| `BR-PROMO-01` | Khuyến mãi (`promotions`) áp dụng tự động trên từng dòng vé (`ADULT`, `CHILD`), không áp dụng cho `INFANT`. Quy tắc loại trừ chuyến bay (`promotion_excluded_flights`) luôn ưu tiên cao hơn phạm vi áp dụng (`promotion_scopes`). |
| `BR-VOU-01` | Voucher (`vouchers`) áp dụng trên tổng đơn đặt vé thông qua Ví Voucher (`user_vouchers`), gồm 2 hình thức phân phối: `GLOBAL` (khách tự nhận từ Kho Voucher với kiểm soát chống vượt `claim_limit`) và `ASSIGNED` (ADMIN phát tặng). |
| `BR-NEWS-01` | Bài viết tin tức (`news_items`) dùng vòng đời `DRAFT` → `PUBLISHED` ↔ `UNPUBLISHED`; bắt buộc có ít nhất 1 chuyên mục trước khi `PUBLISH` và nội dung HTML phải được lọc chống XSS. |
