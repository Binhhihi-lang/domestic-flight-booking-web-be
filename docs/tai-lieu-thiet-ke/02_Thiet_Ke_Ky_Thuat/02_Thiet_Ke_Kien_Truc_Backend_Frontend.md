# THIẾT KẾ KIẾN TRÚC HỆ THỐNG (BACKEND & FRONTEND ARCHITECTURE DESIGN)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phương pháp luận:** Thiết kế Kiến trúc Phần mềm Phân tầng & Hướng Thành phần (Design-First Architecture)  
**Phạm vi:** Kiến trúc Tổng thể Hệ thống · Thiết kế Kiến trúc Backend (Spring Boot) · Thiết kế Kiến trúc Frontend (Angular) · Thiết kế Cơ chế Bảo mật & Xử lý Đồng thời

---

## 1. Thiết kế Kiến trúc Tổng thể Hệ thống (System Context & Topology)

Hệ thống được thiết kế theo mô hình **Client–Server tách biệt (Decoupled SPA & RESTful WebAPI)**, gồm 4 khối thành phần cốt lõi giao tiếp qua các giao thức chuẩn:

1. **Khối Giao diện Người dùng & Reverse Proxy (Frontend SPA + Nginx):**
   - Xây dựng trên nền tảng **Angular 22**, đóng vai trò tầng trình diễn (Presentation Tier) chạy trên trình duyệt của người dùng (Khách vãng lai, Khách hàng, Nhân viên vận hành, Quản trị viên).
   - Triển khai phía sau **Nginx Reverse Proxy** (`nginx.conf`): phục vụ tệp tĩnh Angular SPA (`try_files`), chuyển tiếp lưu lượng **HTTP/HTTPS RESTful API** (`/api/**` với JSON `snake_case` + Bearer JWT) và nâng cấp kết nối **WebSocket STOMP** (`/ws` với `proxy_http_version 1.1`, `Upgrade $http_upgrade`, `Connection "upgrade"`, `proxy_buffering off`, timeout dài) tới Backend Spring Boot.
2. **Khối Máy chủ Ứng dụng (Backend Application Server):**
   - Xây dựng trên nền tảng **Java 17 / Spring Boot 4.1.1** theo kiến trúc **Monolith Phân tầng Nghiêm ngặt (Layered Modular Monolith)** kết hợp **Spring WebSocket STOMP Message Broker** (`/ws`, `/app/**`, `/topic/**`, `/queue/**`).
   - Đảm nhiệm toàn bộ kiểm soát bảo mật (REST + STOMP `CONNECT`/`SUBSCRIBE`), phân quyền RBAC, xử lý quy tắc nghiệp vụ, định giá 4 bước, kiểm soát đồng thời giữ ghế, hỗ trợ khách hàng thời gian thực, phát thông báo In-app và điều phối tích hợp dịch vụ ngoài.
3. **Khối Hạ tầng Lưu trữ Dữ liệu (Data Persistence & In-Memory Store):**
   - **Cơ sở dữ liệu Quan hệ (`PostgreSQL 18.6`):** Lưu trữ bền vững **36 bảng** dữ liệu nghiệp vụ (gồm 34 bảng lõi và 2 bảng hỗ trợ trực tuyến `chat_conversations`, `chat_messages`) có tính toàn vẹn tham chiếu cao, kiểm soát lược đồ bằng **Flyway Migration** (`V1`–`V29`) và sử dụng chỉ mục mở rộng `btree_gist` để chống chồng lấn khoảng thời gian định giá.
   - **Kho Dữ liệu Bộ nhớ Đệm (`Redis 7.2`):** Lưu trữ dữ liệu trạng thái có thời hạn tự hủy (TTL) và tần suất truy xuất cao, bao gồm: Danh sách thu hồi Access Token (`InvalidatedToken`), Danh sách Refresh Token hợp lệ (`RefreshToken`), Bộ nhớ đệm quyền hạn người dùng (`CachedAuthorities`), Mã khôi phục mật khẩu (`PasswordResetToken`), Khóa phân tán giữ ghế (`Distributed Lock`) và **Trạng thái trực tuyến nhân viên hỗ trợ (`chat:online:staff`)**.
4. **Khối Dịch vụ Tích hợp Bên ngoài (External Services):**
   - **Cổng Thanh toán Trực tuyến (`VNPay`, `payOS VietQR`):** Xử lý giao dịch thanh toán và gửi thông báo kết quả bất đồng bộ qua IPN/Webhook được bảo vệ bằng chữ ký số `HMAC-SHA512` / `HMAC-SHA256`.
   - **Dịch vụ Lưu trữ Đa phương tiện (`Cloudinary`):** Lưu trữ và phân phối hình ảnh (ảnh đại diện, logo hãng bay, hình ảnh thành phố, banner khuyến mãi, ảnh bìa tin tức) qua mạng CDN.
   - **Dịch vụ Thư điện tử (`SMTP Mail Server`):** Gửi email thông báo xác nhận đặt chỗ, vé điện tử và khôi phục mật khẩu.

---

## 2. Thiết kế Kiến trúc Backend (Spring Boot Layered Architecture)

### 2.1 Mô hình Phân tầng Nghiêm ngặt (Strict 3-Layer Architecture)

Để đảm bảo tính tách biệt trách nhiệm (Separation of Concerns), khả năng kiểm thử độc lập và dễ bảo trì, kiến trúc Backend được chia thành 3 tầng xử lý chính cùng 1 khối hạ tầng cắt ngang (Cross-cutting Concerns):

| Tầng Kiến trúc | Thành phần (Package) | Trách nhiệm Thiết kế | Quy tắc Ràng buộc Kiến trúc |
| :--- | :--- | :--- | :--- |
| **1. Tầng Giao tiếp Web & Điều khiển**<br>*(Presentation / Web Layer)* | `controller/`, `dto/request/`, `dto/response/` | - Tiếp nhận yêu cầu HTTP REST từ Client.<br>- Kiểm tra định dạng dữ liệu đầu vào (`@Valid`).<br>- Khai báo điểm kiểm tra phân quyền (`@PreAuthorize`).<br>- Ủy quyền xử lý cho tầng Service và đóng gói kết quả vào khung chuẩn `ApiResponse<T>`. | - **Cấm** chứa logic tính toán nghiệp vụ.<br>- **Cấm** gọi trực tiếp tới `Repository`.<br>- **Cấm** nhận hoặc trả trực tiếp đối tượng `Entity`. |
| **2. Tầng Nghiệp vụ & Ánh xạ**<br>*(Business Logic / Service Layer)* | `service/`, `service/mail/`, `mapper/` | - Thực thi toàn bộ quy tắc nghiệp vụ (kiểm tra ràng buộc, tính giá 4 bước, chuyển trạng thái, kiểm tra quyền sở hữu dữ liệu chống IDOR).<br>- Quản lý ranh giới giao dịch (`@Transactional`).<br>- Chuyển đổi hai chiều giữa `Entity` và `DTO` thông qua `MapStruct Mapper`. | - Chỉ giao tiếp với cơ sở dữ liệu thông qua các giao diện `Repository`.<br>- Ném các ngoại lệ nghiệp vụ tường minh (`BusinessException`, `ResourceNotFoundException`, `DuplicateResourceException`). |
| **3. Tầng Truy cập Dữ liệu & Thực thể**<br>*(Data Access / Persistence Layer)* | `repository/`, `repository/redis/`, `entity/`, `entity/redis/` | - Định nghĩa các lớp thực thể JPA (`@Entity`) ánh xạ 1-1 với bảng dữ liệu PostgreSQL và các thực thể Redis (`@RedisHash`).<br>- Cung cấp các giao diện truy vấn `JpaRepository`, `JpaSpecificationExecutor` và `CrudRepository`. | - Mọi quan hệ `@ManyToOne` bắt buộc khai báo `fetch = FetchType.LAZY`.<br>- Không khai báo `@OneToMany` tràn lan trên thực thể để tránh nạp dư thừa và vòng lặp tuần tự hóa. |
| **4. Khối Hạ tầng Cắt ngang**<br>*(Cross-Cutting Infrastructure)* | `security/`, `config/`, `common/`, `exception/` | - Chuỗi bộ lọc xác thực JWT và nạp quyền từ Redis.<br>- Khung phản hồi `ApiResponse`, phân trang `PageData`, bộ lọc HTML chống XSS `HtmlSanitizer`.<br>- Bộ xử lý ngoại lệ tập trung `GlobalExceptionHandler`. | - Phục vụ thống nhất cho cả 3 tầng mà không làm ô nhiễm mã nguồn nghiệp vụ. |

---

### 2.2 Các Mẫu Thiết kế Chủ đạo (Core Design Patterns) trong Backend

#### 2.2.1 Mẫu Template Method cho các Phân hệ Danh mục (`BaseCrudController` & `BaseCrudService`)
Hệ thống có 12 phân hệ quản trị danh mục chia sẻ cùng cấu trúc thao tác chuẩn: Xem danh sách phân trang/tìm kiếm, Xem chi tiết theo ID, Tạo mới, Cập nhật, Bật/Tắt trạng thái hoạt động (`toggleActive`), Xóa mềm (`delete`), cùng hai thao tác hàng loạt (`bulkToggle` và `bulkDelete`).
Để triệt tiêu mã nguồn lặp lại (DRY) và thống nhất hành vi, hệ thống thiết kế cặp lớp trừu tượng tổng quát:
- **`BaseCrudController<T, ID, Req, Resp>`:** Định nghĩa sẵn 7 phương thức xử lý chuẩn (`list`, `getById`, `create`, `update`, `toggleActive`, `delete`, `bulkToggle`, `bulkDelete`). Các lớp Controller cụ thể (như `AirlineController`, `CityController`, `AirportController`, `AircraftController`, `SeatTypeController`, `PromotionController`, `VoucherController`, `NewsController`, `NewsCategoryController`, `FareClassController`, `FareRuleController`, `BaggageOptionController`) kế thừa từ lớp này, chỉ cần khai báo đường dẫn `@RequestMapping`, quyền `@PreAuthorize` và bộ lọc tìm kiếm đặc thù.
- **`BaseCrudService<T, ID, Req, Resp>`:** Cài đặt khung thuật toán giao dịch cho toàn bộ thao tác CRUD và thao tác hàng loạt, đồng thời định nghĩa các phương thức móc trừu tượng (*abstract hook methods*) để lớp con cài đặt chi tiết riêng của từng thực thể:
  - `resourceName()`: Tên tài nguyên phục vụ ghi nhật ký và thông báo lỗi.
  - `toResponse(T entity)`: Chuyển đổi Entity sang Response DTO qua MapStruct.
  - `createEntity(Req request)`: Khởi tạo và kiểm tra ràng buộc khi tạo mới.
  - `updateEntity(T entity, Req request)`: Cập nhật các thuộc tính hợp lệ.
  - `softDelete(T entity)`: Đánh dấu `isDeleted = true`, `deletedAt = now()`.
  - `setActive(T entity, boolean active)`: Cập nhật cờ `isActive`.
  - `search(ListQuery query, Map<String, String> filters)`: Xây dựng truy vấn động có lọc `isDeleted = false`.

#### 2.2.2 Mẫu Thiết kế Bảo mật Slim JWT kết hợp Bộ nhớ đệm Phân quyền Redis
Thay vì nhồi toàn bộ danh sách hơn 60 mã Permission vào trong chuỗi JWT (làm phình kích thước gói tin HTTP và không thể cập nhật quyền ngay khi Admin đổi Role của người dùng), kiến trúc bảo mật được thiết kế theo mô hình **Slim JWT + Redis RBAC Store**:
1. **Cấu trúc JWT Access Token tối giản:** Chỉ chứa định danh người dùng (`sub`), mã định danh token duy nhất (`jti`), loại token (`type = ACCESS`), vai trò (`roles`) và thời hạn (`iat`, `exp`).
2. **Kiểm tra thu hồi Token (`CustomJwtDecoder`):** Tại mỗi yêu cầu, bộ giải mã xác minh chữ ký HS256 và kiểm tra mã `jti` trong bảng băm Redis `InvalidatedToken`. Nếu tồn tại, yêu cầu bị từ chối ngay với mã lỗi `1002`.
3. **Nạp quyền hạn tốc độ cao (`CustomJwtAuthenticationConverter`):** Bộ chuyển đổi trích xuất `userId` từ Token, tra cứu danh sách quyền (`CachedAuthorities`) trên Redis. Nếu bộ nhớ đệm chưa có (Cache Miss), hệ thống nạp từ PostgreSQL (`users → roles → role_permissions → permissions`) và lưu lại vào Redis. Khi Admin đổi Role hoặc khóa tài khoản người dùng, hệ thống lập tức xóa khóa `CachedAuthorities` tương ứng trên Redis để quyền mới có hiệu lực ngay ở request kế tiếp.

#### 2.2.3 Mẫu Thiết kế Khóa 3 Lớp Chống Tranh chấp Giữ ghế (`SeatHoldService` & `SeatInventoryService`)
Bài toán giữ ghế máy bay dưới tải đồng thời cao được giải quyết bằng kiến trúc phòng vệ 3 lớp tuần tự:
- **Lớp 1 (Khóa phân tán trên RAM Redis):** Sử dụng `StringRedisTemplate.opsForValue().setIfAbsent("lock:seat:" + flightSeatId, token, Duration.ofSeconds(5))` (*"chốt cửa tạm 5 giây trên RAM để chặn ngay các luồng bấm cùng một ghế; giải phóng bằng Lua Script kiểm tra đúng token trong khối `finally`"*).
- **Lớp 2 (Cập nhật 1 bước có điều kiện trên DB & Khóa lạc quan `@Version`):** Thực thi 1 lệnh `UPDATE flight_seats SET status = 'HOLD', version = version + 1 WHERE id = :flightSeatId AND status = 'AVAILABLE'` trong `@Transactional`:
  - *"PostgreSQL tự khóa riêng dòng ghế đó khi `UPDATE`, bắt các yêu cầu cùng lúc phải xếp hàng lần lượt — người đầu tiên thấy `AVAILABLE` nên đổi sang `HOLD` (`rowsAffected = 1`), người đến sau kiểm tra lại thấy đã hết trống (`rowsAffected = 0`) nên bị chặn ngay."*
  - *"Cột `version = version + 1` (`@Version`) hoạt động như số phiên bản: đánh dấu dòng ghế vừa thay đổi để các thao tác lưu (`save`) khác đang cầm bản dữ liệu cũ không thể ghi đè nhầm."*
- **Lớp 3 (Lưới bảo hiểm cuối — Partial Unique Index trên PostgreSQL):** Cơ sở dữ liệu duy trì chỉ mục duy nhất có điều kiện `CREATE UNIQUE INDEX uq_seat_holds_active_per_seat ON seat_holds(flight_seat_id) WHERE status IN ('HOLD', 'CONFIRMED')` (*"luật cứng ở tầng lưu trữ cấm tuyệt đối tồn tại 2 bản ghi cùng giữ 1 ghế trong mọi tình huống"*).

#### 2.2.4 Kiến trúc Hỗ trợ Trực tuyến Thời gian thực (Hybrid REST + WebSocket STOMP + Nginx Proxy)
Hệ thống Chat Hỗ trợ Khách hàng kết hợp **REST API (`/api/chat/**`)** cho các thao tác truy vấn lịch sử phân trang/đồng bộ sau reconnect (`after_id`), tạo hội thoại, tiếp nhận (`assign`), trả hàng chờ (`release`), chuyển tiếp (`reassign`), đóng (`close`), upload ảnh Cloudinary và **Native WebSocket STOMP (`/ws`)** cho truyền thông 2 chiều độ trễ thấp:
1. **Nginx WebSocket Reverse Proxy (`domestic-flight-booking-web-frontend/nginx.conf`):**
   - Khối `location ^~ /ws` chuyển tiếp kết nối tới Backend Spring Boot với `proxy_http_version 1.1`, `proxy_set_header Upgrade $http_upgrade`, `proxy_set_header Connection "upgrade"` (hoặc `$connection_upgrade`), `proxy_set_header Host $host`, `proxy_buffering off` và timeout đọc/ghi dài (`proxy_read_timeout`, `proxy_send_timeout`) để duy trì phiên WebSocket ổn định trong môi trường Docker/Production.
2. **Spring WebSocket STOMP & Bảo mật Kênh (`WebSocketConfig` + `WebSocketAuthChannelInterceptor`):**
   - Đăng ký endpoint native WebSocket `/ws` (không dùng SockJS), cấu hình `setAllowedOriginPatterns` từ `app.cors.allowed-origins` và dùng chung `JsonMapper` (`SNAKE_CASE`) để payload STOMP đồng nhất 100% với REST API.
   - `SecurityConfig` cho phép bước HTTP Handshake tại `/ws`, `/ws/**`; xác thực thực sự diễn ra ở tầng STOMP `CONNECT` thông qua header `Authorization: Bearer <token>` (giải mã bằng `CustomJwtDecoder`, kiểm tra Redis Blacklist `InvalidatedToken`, nạp `CachedAuthorities` từ Redis).
   - Chặn IDOR ngay tại STOMP `SUBSCRIBE`: `/topic/chat/queue` yêu cầu quyền `CHAT_SUPPORT_READ`; `/topic/chat/conversations/{id}` yêu cầu là chủ hội thoại hoặc có quyền `CHAT_SUPPORT_READ`.
3. **Định tuyến Tự động, Chống Tranh chấp & Tích hợp Thông báo In-app:**
   - `ChatPresenceService` theo dõi nhân viên trực tuyến qua `SessionConnectedEvent`/`SessionDisconnectEvent` và lưu vào Redis `chat:online:staff`, phát sự kiện tới `/topic/chat/presence`.
   - `ChatService` thực hiện Hybrid Auto-Routing (Least-Busy) khi tạo hội thoại, dùng Atomic Conditional SQL Update khi `assign` từ hàng chờ `WAITING`, làm sạch nội dung bằng `jsoup` (`Safelist.none()`) và gọi `NotificationService` phát thông báo In-app (`CHAT_MESSAGE`, `CHAT_CONVERSATION_ASSIGNED`) cho đủ 4 luồng (khách nhắn → Admin/Staff, Admin trả lời → Khách, Staff trả lời → Khách, Admin chuyển tiếp → Staff).

---

### 2.3 Thiết kế Cấu trúc Gói Phần mềm Backend (Backend Package Structure)

| Gói (Package) | Các Lớp Thành phần Chính | Vai trò trong Thiết kế |
| :--- | :--- | :--- |
| `common` | `ApiResponse<T>`, `PageData<T>`, `ListQuery`, `PageMapper`, `HtmlSanitizer` | Khung dữ liệu phản hồi chuẩn, chuẩn hóa tham số phân trang/sắp xếp và bộ lọc làm sạch HTML chống XSS. |
| `config` | `SecurityConfig`, `CustomJwtDecoder`, `CustomJwtAuthenticationConverter`, `JwtAuthenticationEntryPoint`, `CustomAccessDeniedHandler`, `CorsConfig`, `WebSocketConfig`, `WebSocketAuthChannelInterceptor`, `CloudinaryConfig`, `PricingProperties`, `VnpayConfig`, `PayosConfig`, `OpenApiConfig` | Cấu hình chuỗi bộ lọc bảo mật REST & STOMP WebSocket (`/ws`), tích hợp đám mây, tham số định giá (`childFarePercent = 75`, `infantFarePercent = 10`) và cấu hình cổng thanh toán. |
| `security` | `JwtService`, `UserDetailsServiceImpl`, `SecurityUtils` | Dịch vụ ký/xác thực JWT HS256, nạp thông tin xác thực người dùng kèm bộ nhớ đệm quyền hạn và tiện ích lấy định danh người dùng hiện tại. |
| `exception` | `ErrorCode`, `AppException`, `BusinessException`, `ResourceNotFoundException`, `DuplicateResourceException`, `GlobalExceptionHandler` | Hệ thống phân cấp ngoại lệ nghiệp vụ và bộ đón bắt ngoại lệ toàn cục chuyển đổi mọi lỗi về `ApiResponse` chuẩn. |
| `controller` | `BaseCrudController`, `ChatController`, `ChatWebSocketController` cùng 40 lớp Controller chia theo 3 phân vùng (`/api/public/**`, `/api/**`, `/api/admin/**`) và STOMP (`/app/**`) | Điểm tiếp nhận REST API và WebSocket STOMP cho toàn bộ các phân hệ Phase 1, Phase 2, Phase 3 và Live Chat. |
| `service` | `BaseCrudService`, `ChatService`, `ChatPresenceService`, `NotificationService` cùng 27+ lớp Service nghiệp vụ và gói con `service/mail/` (`MailService`, `SmtpMailService`) | Thực thi toàn bộ quy tắc nghiệp vụ, điều phối giao dịch, tính giá, giữ ghế, thanh toán, xuất vé, chat realtime và gửi thông báo. |
| `mapper` | `UserMapper`, `AirlineMapper`, `CityMapper`, `AirportMapper`, `AircraftMapper`, `SeatTypeMapper`, `FareClassMapper`, `FareRuleMapper`, `BaggageOptionMapper`, `FlightMapper`, `FlightFareMapper`, `ChatMapper` | Các giao diện MapStruct tự động sinh mã chuyển đổi giữa JPA Entity và Response/Request DTO. |
| `repository` | 32 giao diện JPA Repository (gồm `ChatConversationRepository`, `ChatMessageRepository`) và gói con `repository/redis/` (4 giao diện Redis Repository) | Giao tiếp truy vấn dữ liệu với PostgreSQL và Redis. |
| `entity` | 32 lớp JPA Entity (gồm `ChatConversation`, `ChatMessage`), các kiểu liệt kê (`Enum`, gồm `ChatConversationStatus`, `ChatMessageType`, `ChatSenderRole`, `NotificationType`) và gói con `entity/redis/` (4 lớp Redis Hash) | Mô hình hóa dữ liệu miền (Domain Model) và trạng thái phiên. |
| `dto` | Gói `dto/request/` (32 lớp Request DTO) và `dto/response/` (34 lớp Response DTO) | Hợp đồng dữ liệu đầu vào (kèm chú thích Bean Validation) và đầu ra của WebAPI. |

---

## 3. Thiết kế Kiến trúc Frontend (Angular Modular & Reactive Architecture)

### 3.1 Nguyên tắc Kiến trúc Frontend
Ứng dụng Frontend được thiết kế theo kiến trúc **Standalone Component-Based & Signal-Driven Reactivity** trên nền tảng Angular hiện đại:
1. **100% Standalone Components:** Loại bỏ hoàn toàn `NgModule`, giúp cây phụ thuộc của từng màn hình tường minh và tối ưu hóa việc tách gói mã nguồn (`Code Splitting` / `Lazy Loading`).
2. **Quản lý Trạng thái Phản ứng bằng Angular Signals (`signal`, `computed`, `input`, `output`):** Kết hợp với chiến lược `ChangeDetectionStrategy.OnPush` trên toàn bộ Component để chỉ cập nhật đúng nhánh DOM có dữ liệu thay đổi, giảm thiểu chi phí dựng hình trên các màn hình phức tạp như Sơ đồ ghế máy bay 180–300 chỗ hoặc Bảng kết quả tìm kiếm chuyến bay.
3. **Phân tách Trách nhiệm Hệ thống Giao diện (Design System Partitioning):**
   - **Tầng Hành vi & Điều khiển (`Angular Material`):** Đảm nhận các thành phần tương tác phức tạp đòi hỏi tính trợ năng (Accessibility) cao như Hộp thoại (`MatDialog`), Bảng dữ liệu (`MatTable`), Điều khiển biểu mẫu (`MatSelect`, `MatDatepicker`), Menu.
   - **Tầng Bố cục & Hệ thống Token (`Tailwind CSS` & CSS Custom Properties `_tokens.scss`):** Đảm nhận lưới bố cục đáp ứng (`Responsive Grid/Flexbox` cho `375px`, `768px`, `1440px`), khoảng cách, kiểu chữ và màu sắc ngữ nghĩa theo trạng thái.

---

### 3.2 Phân tầng Cấu trúc Mô-đun Frontend (`Core` · `Shared` · `Features`)

Kiến trúc mã nguồn Frontend (`src/app/`) được phân chia thành 3 phân tầng rõ ràng thông qua hệ thống định danh đường dẫn (`@core/*`, `@shared/*`, `@features/*`, `@env/*`):

| Phân tầng | Thư mục / Thành phần | Trách nhiệm Thiết kế |
| :--- | :--- | :--- |
| **1. Tầng Lõi Hạ tầng (`@core/*`)**<br>*(Singleton Core Layer)* | - `core/services/` & `core/chat/`: `AuthService`, `TokenService`, `BaseCrudService`, `SanitizeService`, `NotificationService`, **`ChatApiService`**, **`ChatSocketService`** (`@stomp/stompjs` native WS tới `/ws`, heartbeat `10s`, reconnect `5s`).<br>- `core/interceptors/`: `auth.interceptor.ts`.<br>- `core/guards/`: `auth.guard.ts`, `staff.guard.ts`, `admin.guard.ts`.<br>- `core/models/`: Các `interface` TypeScript ánh xạ 1-1 với DTO `snake_case` của Backend. | - Khởi tạo một lần duy nhất (`providedIn: 'root'`) cho toàn ứng dụng.<br>- `auth.interceptor` tự động đính kèm header `Authorization: Bearer <token>` vào mọi yêu cầu HTTP và đón bắt lỗi `401/1002` để giải phóng phiên.<br>- `ChatSocketService` tự lấy Access Token mới nhất trong `beforeConnect`, expose Angular Signals (`connectionState`, `supportOnlineCount`, `queueEvents`) và tự động đồng bộ tin nhắn bị lỡ sau reconnect.<br>- Hệ thống `Route Guards` bảo vệ các nhánh đường dẫn theo đúng vai trò (`CUSTOMER`, `STAFF`, `ADMIN`) và Permission. |
| **2. Tầng Thành phần Dùng chung (`@shared/*`)**<br>*(Reusable Shared Layer)* | - `shared/crud/`: Khung bảng dữ liệu CRUD, bộ lọc tìm kiếm, phân trang và thanh thao tác hàng loạt dùng chung.<br>- `shared/ui/` & `shared/components/`: `AppButton`, `AppCard`, `StatusBadge`, `SkeletonBlock`, `ConfirmDialog`, `PageHeader`, `EmptyState`, `BrandLogo`, `NotificationBell` (hỗ trợ hiển thị & điều hướng sâu tới chat khi nhấn thông báo `CHAT_MESSAGE` / `CHAT_CONVERSATION_ASSIGNED`). | - Chứa các thành phần giao diện thuần túy (Dumb/Presentational Components) không phụ thuộc vào trạng thái của một màn hình cụ thể, được tái sử dụng xuyên suốt các cổng giao diện. |
| **3. Tầng Tính năng Nghiệp vụ (`@features/*`)**<br>*(Lazy-Loaded Feature Portals)* | - **Cổng Công khai & Khách hàng (`features/client/` & `features/chat/`):** Trang chủ & Khung tìm kiếm, Kết quả chuyến bay & So sánh hạng vé, Luồng đặt vé (Hành khách → Chọn ghế sơ đồ 3-3 → Hành lý → Xem lại đơn & Áp Voucher → Thanh toán → Xác nhận → Vé điện tử), Tin tức, Khuyến mãi, Tra cứu đặt chỗ, Quản lý tài khoản & Ví Voucher, **`CustomerChatWidgetComponent`** (bong bóng chat nổi góc dưới phải, hỗ trợ deep-link `/?openChat=1&conversationId=...`).<br>- **Cổng Quản trị & Vận hành (`features/admin/` & `staff/`):** Dashboard tổng quan/vận hành, Báo cáo doanh thu, 12 màn hình CRUD Danh mục nền, Cấu hình sơ đồ ghế máy bay, Quản lý Chuyến bay/Giá bán/Tồn ghế, Quản lý Đặt chỗ, Quản lý Người dùng & RBAC, **`SupportChatInboxComponent`** (`/admin/support-chat`, bố cục 3 cột, chuyển tiếp hội thoại, responsive `375px`/`768px`/`1440px`, ẩn thanh cuộn dọc, tự cuộn xuống cuối, nhấn `Enter` gửi & xóa ô nhập tức thì). | - Mỗi nhóm tính năng được nạp trễ (`loadComponent` / `loadChildren`) qua bộ định tuyến `app.routes.ts`, tách biệt rõ khung bố cục khách hàng (`ClientLayout`) và khung bố cục quản trị (`AdminLayout`). |

---

## 4. Thiết kế Luồng Tương tác Xuyên Tầng (End-to-End Interaction Flows)

### 4.1 Luồng Xử lý Yêu cầu Chuẩn & Kiểm soát Lỗi Thống nhất
1. **Khởi tạo yêu cầu từ Giao diện:** Người dùng thao tác trên `Feature Component` → Component gọi phương thức trên `Core Service` tương ứng.
2. **Đính kèm Thông tin Xác thực:** `auth.interceptor` tại Frontend tự động đọc Access Token từ `TokenService` và gắn vào HTTP Header `Authorization: Bearer <token>`.
3. **Xác thực & Phân quyền tại Backend:** Yêu cầu đi qua `SecurityFilterChain` → `CustomJwtDecoder` kiểm tra chữ ký HS256 và đối chiếu Redis `InvalidatedToken` → `CustomJwtAuthenticationConverter` nạp danh sách Permission từ Redis `CachedAuthorities` → `@PreAuthorize` tại `Controller` kiểm tra quyền thực thi.
4. **Thực thi Nghiệp vụ & Giao dịch:** `Controller` kiểm tra `@Valid` trên `Request DTO` → gọi `Service` trong ngữ cảnh `@Transactional` → `Service` tương tác với `Repository` (PostgreSQL / Redis) và dùng `MapStruct Mapper` chuyển kết quả từ `Entity` sang `Response DTO`.
5. **Đóng gói Phản hồi & Xử lý Ngoại lệ:**
   - Nếu thành công: `Controller` trả về `ApiResponse.success(data)` với mã `code = 1000`.
   - Nếu xảy ra lỗi (dữ liệu không hợp lệ, không tìm thấy, trùng mã, vi phạm quy tắc nghiệp vụ, thiếu quyền): `GlobalExceptionHandler` (`@RestControllerAdvice`) tự động đón bắt và chuyển đổi thành `ApiResponse.error(code, message)` theo bảng mã chuẩn (`1001`–`1008`, `9999`), giúp Frontend luôn nhận được một cấu trúc JSON đồng nhất để hiển thị thông báo cho người dùng.
