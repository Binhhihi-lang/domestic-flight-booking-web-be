# Hướng dẫn & Đặc tả Rate Limiting — VinaFly Backend

Tài liệu giải thích khái niệm **API Rate Limiting**, sơ đồ luồng chặn request trong hệ thống `domestic-flight-booking-web-backend`, cấu hình ngưỡng theo từng nhóm endpoint và cách tự kiểm thử.

---

## 1. Rate Limiting là gì? Tại sao dự án cần?

**Rate Limiting** (giới hạn tần suất gọi API) là cơ chế kiểm soát **số lượng request tối đa** mà một địa chỉ IP được phép gửi tới server trong một khoảng thời gian cố định (ví dụ: tối đa `15` lần trong `60` giây).

Nếu người dùng hoặc bot gửi vượt ngưỡng đó, server sẽ **chặn ngay từ cổng vào (Filter)** và trả về **`HTTP 429 Too Many Requests`** mà **không cho chạm tới Controller hay Database**.

### 3 tình huống tấn công cơ bản được chặn
1. **Brute-force mật khẩu:** Kẻ xấu dùng tool thử hàng nghìn mật khẩu vào `POST /api/auth/login` → bị chặn sau 15 lần/phút.
2. **Spam tài nguyên / tạo đơn rác:** Bot gọi `POST /api/bookings` hoặc `POST /api/auth/register` liên tục → bị chặn sớm trước khi ghi DB.
3. **Bot cào dữ liệu làm quá tải VPS:** Script quét giá vé gọi `GET /api/public/flights/search` dồn dập → bị giới hạn ở 60 lần/phút/IP.

---

## 2. Sơ đồ luồng chặn Request (Architecture & Decision Flow)

```mermaid
flowchart TD
    A["Client (Trình duyệt / Postman / Bot)"] --> B["Nginx Reverse Proxy (gắn X-Forwarded-For & X-Real-IP)"]
    B --> C["RateLimitFilter (Order: HIGHEST_PRECEDENCE + 10)"]

    C --> D{"Bỏ qua kiểm tra? (disabled / OPTIONS / ngoài /api / webhook thanh toán)"}
    D -- "Có (Bỏ qua)" --> J["Spring Security & Controller xử lý bình thường"]
    D -- "Không (Cần kiểm tra)" --> E["Phân loại Bucket theo Method + URI (auth / public_search / booking_mutation / default)"]

    E --> F["Lấy IP thật của Client (X-Forwarded-For -> X-Real-IP -> remoteAddr)"]
    F --> G["RateLimitService.checkAndConsume(bucket, ip, max, window)"]

    G --> H{"Redis khả dụng?"}
    H -- "Có" --> H1["Chạy Redis Lua Script liền 1 mạch (INCR + EXPIRE + TTL)"]
    H -- "Lỗi / Không có Redis" --> H2["Fallback bộ đếm In-Memory (ConcurrentHashMap)"]

    H1 --> I{"count <= maxRequests?"}
    H2 --> I

    I -- "Có (Cho phép)" --> K["Gắn header X-RateLimit-Limit & X-RateLimit-Remaining"]
    K --> J

    I -- "Không (Vượt ngưỡng)" --> L["Chặn ngay! Trả HTTP 429 Too Many Requests + Header Retry-After + JSON code 1009"]
```

---

## 3. Sơ đồ tuần tự minh họa (Ví dụ ngưỡng `2 req / 60s`)

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client (IP 203.0.113.10)
    participant Filter as RateLimitFilter
    participant Redis as Redis (key: rate_limit:auth:203.0.113.10)
    participant Controller as AuthController & DB

    Client->>Filter: POST /api/auth/login (Lần 1)
    Filter->>Redis: Lua INCR -> count=1, EXPIRE 60s, ttl=60
    Redis-->>Filter: allowed=true, remaining=1
    Filter->>Controller: Cho đi tiếp
    Controller-->>Client: 200 OK (X-RateLimit-Limit: 2, Remaining: 1)

    Client->>Filter: POST /api/auth/login (Lần 2)
    Filter->>Redis: Lua INCR -> count=2, ttl=58
    Redis-->>Filter: allowed=true, remaining=0
    Filter->>Controller: Cho đi tiếp
    Controller-->>Client: 200 OK (X-RateLimit-Limit: 2, Remaining: 0)

    Client->>Filter: POST /api/auth/login (Lần 3 - Vượt ngưỡng!)
    Filter->>Redis: Lua INCR -> count=3, ttl=55
    Redis-->>Filter: allowed=false, retryAfter=55s
    Note over Filter,Controller: Request bị chặn tại Filter, KHÔNG chạm tới Controller / DB
    Filter-->>Client: 429 Too Many Requests (Retry-After: 55, JSON code: 1009)
```

---

## 4. Giải thích kỹ thuật bên trong (Code thực tế)

### 4.1 Thuật toán Fixed Window + Redis Lua Script
Trong `RateLimitService.java`, mỗi nhóm endpoint + IP tạo ra một key dạng:
```text
rate_limit:<bucket>:<client_ip>
Ví dụ: rate_limit:auth:203.0.113.10
```

Thay vì gọi 2 lệnh rời `INCR` rồi `EXPIRE` (có nguy cơ app sập giữa 2 lệnh làm key sống vĩnh viễn và khóa IP mãi mãi), hệ thống dùng **1 đoạn Lua Script chạy liền một mạch trong 1 bước duy nhất trên Redis** ("tăng số lần gọi và đặt thời gian tự hủy cùng lúc, không bị ngắt quãng giữa chừng"):
1. Tăng bộ đếm `INCR key`.
2. Nếu `count == 1`, đặt hạn sống `EXPIRE key windowSeconds`.
3. Nếu vì lý do nào đó `TTL < 0`, tự phục hồi lại `EXPIRE`.
4. Trả về `{current, ttl}` trong đúng 1 vòng gọi mạng (1 round-trip).

### 4.2 Graceful Fallback (Chống lỗi dây chuyền)
Nếu Redis tạm thời mất kết nối (hoặc chạy test không bật Redis), `RateLimitService` tự động chuyển sang bộ đếm `ConcurrentHashMap` trong bộ nhớ (kèm tự dọn key hết hạn) để API không bao giờ bị lỗi `500`.

### 4.3 Tại sao phải loại trừ Webhook thanh toán?
Trong `RateLimitFilter.shouldNotFilter(...)`, các đường dẫn sau luôn được bỏ qua:
- `OPTIONS` (CORS preflight từ trình duyệt).
- Đường dẫn tĩnh / Swagger / WebSocket (không bắt đầu bằng `/api/`).
- `/api/payments/vnpay/**`, `/api/payments/payos/**`, `/api/payments/callback` — vì cổng thanh toán thường gửi IPN từ một vài IP cố định; nếu chặn nhầm sẽ gây mất xác nhận đơn đã trả tiền.

### 4.4 Phân biệt Key Rate Limit theo IP với Key Phiên/Quyền trong Redis
Một điểm thường gây hiểu nhầm là tại sao Rate Limiting dùng Redis mà **không phụ thuộc vào việc người dùng đã đăng nhập**:
- **Rate Limiting (`RateLimitService`):** Định danh theo **địa chỉ IP** (`rate_limit:<bucket>:<client_ip>`) và chạy ở `RateLimitFilter` (`Order: HIGHEST_PRECEDENCE + 10`) **trước** chuỗi lọc xác thực của Spring Security. Nhờ vậy, hệ thống chặn được ngay cả các request **chưa có JWT** (như tool brute-force mật khẩu vào `/api/auth/login` hay bot quét `/api/public/flights/search`).
- **Nhận biết người dùng đăng nhập, thu hồi phiên & quyền RBAC:** Nằm ở các tập key Redis tách biệt do `CustomJwtDecoder` và `UserDetailsServiceImpl` quản lý (`InvalidatedToken` khi đăng xuất, `RevokedUserSession` khi khóa tài khoản/đổi quyền, `CachedAuthorities` để nạp quyền RBAC không cần truy vấn DB mỗi request).

---

## 5. Bảng cấu hình 4 nhóm Endpoint

Khai báo tại `RateLimitProperties.java` và `application.properties` (không hardcode, có thể ghi đè qua biến môi trường):

| Nhóm (`bucket`) | Đường dẫn áp dụng | Mặc định | Biến môi trường ghi đè |
|---|---|---|---|
| `auth` | `POST` `/api/auth/login`, `/register`, `/forgot-password`, `/reset-password`, `/google` | `15` req / `60s` / IP | `RATE_LIMIT_AUTH_MAX`, `RATE_LIMIT_AUTH_WINDOW_SECONDS` |
| `public_search` | `GET` `/api/public/flights/**`, `/api/public/bookings/lookup`, `/api/public/e-tickets/verify` | `60` req / `60s` / IP | `RATE_LIMIT_PUBLIC_SEARCH_MAX`, `RATE_LIMIT_PUBLIC_SEARCH_WINDOW_SECONDS` |
| `booking_mutation` | `POST` `/api/bookings/**` | `30` req / `60s` / IP | `RATE_LIMIT_BOOKING_MUTATION_MAX`, `RATE_LIMIT_BOOKING_MUTATION_WINDOW_SECONDS` |
| `default` | Mọi `/api/**` còn lại | `180` req / `60s` / IP | `RATE_LIMIT_DEFAULT_MAX`, `RATE_LIMIT_DEFAULT_WINDOW_SECONDS` |

- **Bật/tắt nhanh toàn cục:** `RATE_LIMIT_ENABLED=true|false` (đặt `false` khi cần chạy stress test `k6` cường độ cao).
- **Đọc IP sau Nginx/Cloudflare:** `RATE_LIMIT_TRUST_PROXY_HEADERS=true`.

### Định dạng Response khi bị chặn (`HTTP 429`)
- **Headers:**
  - `X-RateLimit-Limit: 15`
  - `X-RateLimit-Remaining: 0`
  - `Retry-After: 42`
- **Body JSON:**
  ```json
  {
    "code": 1009,
    "message": "Bạn gửi yêu cầu quá nhanh, vui lòng thử lại sau 42 giây",
    "data": null
  }
  ```

---

## 6. Cách kiểm thử Rate Limiting

### Cách 1 — Chạy test tự động (không cần bật server/Redis)
```powershell
.\domestic-flight-booking-web-backend\mvnw.cmd -s D:\Maven\.m2\settings.xml test -f domestic-flight-booking-web-backend\pom.xml -Dtest="RateLimitServiceTest,RateLimitApiIntegrationTest"
```
**Vì sao không cần bật Redis vẫn chạy được test tự động?**
- `RateLimitServiceTest` dùng Mockito giả lập (`@Mock`) `StringRedisTemplate` để kiểm tra cả 3 nhánh logic: Redis cho phép, Redis chặn vượt ngưỡng, và Redis lỗi kết nối → tự fallback sang `ConcurrentHashMap`.
- `RateLimitApiIntegrationTest` dùng `@WebMvcTest(AuthController.class)` nên Spring chỉ dựng tầng Web/Filter mà không khởi tạo bean `StringRedisTemplate`. Khi đó `ObjectProvider<StringRedisTemplate>.getIfAvailable()` trả `null`, giúp kiểm chứng trọn vẹn luồng `RateLimitFilter` → `RateLimitService` (qua bộ đếm in-memory) → trả `HTTP 429` (`code: 1009`) và tách biệt IP qua header `X-Forwarded-For` ngay trên CI.

### Cách 2 — Thử trực tiếp trên local (`http://localhost:8080`)
Gửi 17 lần liên tiếp vào `/api/auth/login` bằng PowerShell:
```powershell
1..17 | ForEach-Object {
  $i = $_
  try {
    $r = Invoke-WebRequest -Method Post -Uri "http://localhost:8080/api/auth/login" `
      -ContentType "application/json" -Body '{"email":"test@test.com","password":"wrong"}' -UseBasicParsing
    "Lần $i -> HTTP $($r.StatusCode) | Remaining=$($r.Headers['X-RateLimit-Remaining'])"
  } catch {
    $resp = $_.Exception.Response
    "Lần $i -> HTTP $([int]$resp.StatusCode) | Remaining=$($resp.Headers['X-RateLimit-Remaining']) | Retry-After=$($resp.Headers['Retry-After'])"
  }
}
```
Kết quả kỳ vọng:
- **Lần 1 → 15:** `HTTP 400` (sai tài khoản/mật khẩu), `X-RateLimit-Remaining` giảm dần từ `14` về `0`.
- **Lần 16 → 17:** **`HTTP 429`** kèm `Retry-After` (request đã bị chặn ngay ở `RateLimitFilter`).

---

## 7. Tổng quan Bảo mật & Chống tấn công cơ bản trong VinaFly (Kèm cách kiểm chứng)

Ngoài Rate Limiting, hệ thống áp dụng phòng thủ nhiều lớp xuyên suốt Backend và Frontend:

| Nguy cơ / Mục tiêu bảo mật | Lớp bảo vệ & File cài đặt thực tế | Cách kiểm chứng |
|---|---|---|
| **1. Brute-force / Spam / DoS ứng dụng** | `RateLimitFilter.java`, `RateLimitService.java`, `RateLimitProperties.java` (Redis Lua Script chạy liền 1 mạch + fallback in-memory, 4 bucket, HTTP `429` mã `1009`). | Tự động: `RateLimitServiceTest`, `RateLimitApiIntegrationTest`.<br>Thực tế: chạy script PowerShell 17 request ở Mục 6. |
| **2. XSS (Cross-Site Scripting)** | **2 lớp:**<br>• Backend: `HtmlSanitizer.java` (Jsoup `Safelist.relaxed()`, lọc `<script>`, `<iframe>`, `onerror`, `javascript:` trước khi lưu `NewsService`).<br>• Frontend: Angular auto-escaping + `SanitizeService` (`sanitize.service.ts` dùng `DOMPurify` whitelist thẻ/thuộc tính & chỉ cho phép `https?\|mailto\|tel`). | Tự động BE: `HtmlSanitizerTest`.<br>Tự động FE: `sanitize.service.spec.ts`, `news-detail.spec.ts`. |
| **3. SQL Injection (SQLi)** | 100% truy vấn dùng Spring Data JPA / JPQL (`@Param`) hoặc `JdbcTemplate` parameterized, không cộng chuỗi input người dùng vào câu SQL. | Kiểm thử trên runtime/Postman gửi payload `' OR '1'='1` vào ô tìm kiếm chuyến bay (`keyword`, `departure_airport_code`) → trả `200` rỗng hoặc `400` validate (`1001`), không lỗi SQL `500`. |
| **4. IDOR (Truy cập chéo dữ liệu người khác)** | Các API self-service (`BookingService`, `SeatHoldService`, `PaymentService`, `NotificationService`, `VoucherCustomerController`) luôn đối chiếu chủ sở hữu `ownerId == userId` trích từ JWT `sub`, sai trả `403` (`1003`). Kênh chat WebSocket kiểm tra IDOR tại `WebSocketAuthChannelInterceptor.java`. | Tự động: `SeatHoldServiceTest`, `BookingServiceTest`, `WebSocketAuthChannelInterceptorTest`.<br>Thực tế: dùng JWT của user A gọi `/api/bookings/{id_cua_user_B}` → nhận `403` (`1003`). |
| **5. Xác thực Stateless Slim JWT & Thu hồi phiên tức thời** | Mật khẩu băm `BCryptPasswordEncoder` (`SecurityConfig.java`). Slim JWT ký HS256 (`JwtService`) không nhồi `permissions`. `CustomJwtDecoder.java` kiểm tra Redis `InvalidatedToken` (logout) và `RevokedUserSession` (khóa tài khoản/đổi quyền). | Tự động: `JwtServiceTest`, `AuthServiceTest`, `AuthApiIntegrationTest`, `WebSocketAuthChannelInterceptorTest`.<br>Thực tế: gọi `/api/auth/logout` rồi dùng lại access token cũ → nhận `401` (`1002`). |
| **6. Phân quyền RBAC & Chống leo thang đặc quyền** | `@EnableMethodSecurity` + `@PreAuthorize("hasAuthority('...')")` đặt tại từng method Controller; `SecurityConfig.java` khóa cứng `/api/public/**` chỉ cho `GET`; `RbacAccessGuard.java` chặn gán role `ADMIN` hoặc cấp quyền mình không có. | Tự động: `UserAdminRbacApiIntegrationTest`, `RbacAdminApiIntegrationTest`, `PublicFlightApiIntegrationTest`, `RbacAccessGuardTest`. |
| **7. CORS & tắt CSRF có chủ đích** | `CorsConfig.java` chỉ mở đúng danh sách `CORS_ALLOWED_ORIGINS`. CSRF tắt có chủ đích vì hệ thống chạy hoàn toàn `STATELESS` dùng header `Authorization: Bearer <JWT>`, không lưu phiên bằng cookie. | Tự động: `PublicFlightApiIntegrationTest` (chặn `POST /api/public/**` không token → `401`).<br>Thực tế: kiểm tra `curl -H "Origin: https://evil.com"` không được phép nhận dữ liệu cross-origin. |
| **8. Chống giả mạo Webhook/Callback thanh toán** | `VnpayGatewayService.java` kiểm tra chữ ký **HMAC-SHA512** (`verifySignature`) & đối chiếu số tiền (`04 Invalid amount`). `PayosGatewayService.java` kiểm tra chữ ký **HMAC-SHA256** (`MessageDigest.isEqual`). `app.payment.mock-enabled=false` trên Docker/Production. | Tự động: `VnpayAndPayosGatewayServiceTest`.<br>Thực tế: gửi IPN/Webhook giả sai chữ ký → VNPay trả `RspCode=97` (`Invalid Signature`), payOS từ chối `INVALID_SIGNATURE`. |
| **9. Chống lộ thông tin lỗi & Giới hạn Upload** | `GlobalExceptionHandler.java` bắt toàn bộ ngoại lệ, ẩn stack trace (lỗi hệ thống trả `500` mã `9999`). Upload giới hạn `6MB` ở Servlet (`application.properties`) và kiểm tra tối đa `5MB` + whitelist MIME (`JPEG`, `PNG`, `WEBP`, `GIF`, `SVG`) + chống path traversal trong `ImageUploadService.java`. | Tự động: `GlobalExceptionHandlerTest`, `ImageUploadServiceTest`. |

### Lệnh chạy nhanh toàn bộ kiểm chứng bảo mật tự động

- **Backend (Maven — `BypassSandbox: true` trên Windows do Mockito/ByteBuddy):**
```powershell
.\domestic-flight-booking-web-backend\mvnw.cmd -s D:\Maven\.m2\settings.xml test -f domestic-flight-booking-web-backend\pom.xml -Dtest="RateLimitServiceTest,RateLimitApiIntegrationTest,HtmlSanitizerTest,AuthApiIntegrationTest,UserAdminRbacApiIntegrationTest,RbacAdminApiIntegrationTest,PublicFlightApiIntegrationTest,RbacAccessGuardTest,JwtServiceTest,WebSocketAuthChannelInterceptorTest,VnpayAndPayosGatewayServiceTest,GlobalExceptionHandlerTest,SeatHoldServiceTest"
```
- **Frontend (Vitest — kiểm thử chống XSS):**
```powershell
cd domestic-flight-booking-web-frontend; npx ng test --watch=false --filter "SanitizeService|ClientNewsDetail"
```
