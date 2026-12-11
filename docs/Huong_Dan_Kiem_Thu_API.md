# Hướng dẫn Kiểm thử API — VinaFly Backend

Tài liệu mô tả chiến lược kiểm thử API 4 lớp của backend `domestic-flight-booking-web-backend`, áp dụng từ tài liệu [huong_dan_kiem_thu_api.pdf](tai-lieu-huong-dan/huong_dan_kiem_thu_api.pdf) vào hệ sinh thái **Spring Boot 4.1.1 / Spring Security / MockMvc / Swagger / Postman / Newman / k6**.

---

## 1. Kiến trúc 4 Lớp Kiểm thử API

| Lớp | Công cụ | Mục đích & Phạm vi | Hạ tầng yêu cầu |
|---|---|---|---|
| **1. Khám phá nhanh** | Swagger UI (`springdoc-openapi`) | Xem tài liệu OpenAPI `/v3/api-docs`, thử endpoint trực tiếp tại `/swagger-ui.html`. | Backend local + DB/Redis |
| **2. Kiểm thử thủ công & End-to-End** | Postman + Newman CLI | Chạy 7 folder tuần tự (Public, RBAC 3 vai trò, Đặt vé E2E, Callback/Hủy, STAFF, ADMIN, 19 Edge cases). | Backend local + DB/Redis |
| **3. API Integration Test tự động** | `@WebMvcTest` + `MockMvc` + `SecurityConfig` | Kiểm thử HTTP routing, Spring Security Filter Chain, `@PreAuthorize`, `@Valid`, `GlobalExceptionHandler` và serialization JSON `snake_case` trong bộ nhớ. | **Không cần DB/Redis** (chạy trực tiếp trên CI) |
| **4. Kiểm thử tải (Load Test)** | `k6` (`scripts/load-test/k6-public-flights.js`) | Đo `p95` latency và tỷ lệ lỗi khi nhiều VUs truy cập đồng thời. | Backend local/staging + `k6` |

---

## 2. Bộ API Integration Test Tự động (`@WebMvcTest` + `MockMvc`)

Nằm tại `src/test/java/com/example/domesticflightbookingwebbackend/api/`:

1. **`AuthApiIntegrationTest`**: Kiểm thử `/api/auth/register`, `/api/auth/login`, `/api/auth/logout` (HTTP `201`, `400` code `1001`/`1007`, `409` code `1005`, `401` code `1002`, `403` code `1003`, chuỗi filter `CustomJwtDecoder` + `CustomJwtAuthenticationConverter`, JSON `snake_case`).
2. **`UserAdminRbacApiIntegrationTest`**: Kiểm chứng ma trận RBAC thực tế trên `/api/admin/users` (chưa đăng nhập → `401`, thiếu quyền `USER_READ`/`USER_CREATE`/`USER_DELETE` → `403`, đủ quyền → `200`/`201` + `PageData`, không tồn tại → `404` code `1004`).
3. **`PublicFlightApiIntegrationTest`**: Kiểm thử `/api/public/flights/search` và quy tắc `SecurityConfig` chỉ mở `GET /api/public/**` (chặn `POST` không token bằng `401`).
4. **`RateLimitApiIntegrationTest`**: Kiểm thử `RateLimitFilter` + `RateLimitService` (header `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `Retry-After`, trả `429 Too Many Requests` mã `1009` khi vượt ngưỡng và tách biệt theo IP qua `X-Forwarded-For`).

### Lệnh chạy chỉ riêng bộ API Integration Test

```powershell
chcp 65001 | Out-Null
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$env:MAVEN_OPTS='-Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8'
.\domestic-flight-booking-web-backend\mvnw.cmd -s D:\Maven\.m2\settings.xml test -f domestic-flight-booking-web-backend\pom.xml -Dtest="*ApiIntegrationTest"
```

---

## 3. Bảng Mã trạng thái HTTP & Mã lỗi Nghiệp vụ Chuẩn (`ErrorCode`)

| HTTP Status | Mã `code` JSON | Ý nghĩa |
|---|---|---|
| `200 OK` | `1000` | Yêu cầu thành công |
| `201 Created` | `1000` | Tạo tài nguyên mới thành công (`register`, `create user`) |
| `400 Bad Request` | `1001` | Dữ liệu đầu vào không hợp lệ (`@Valid`, thiếu query param; `data` chứa danh sách `{field, message}`) |
| `400 Bad Request` | `1007` | Sai email hoặc mật khẩu khi đăng nhập |
| `401 Unauthorized` | `1002` | Chưa gửi JWT hoặc token không hợp lệ/hết hạn (`JwtAuthenticationEntryPoint`) |
| `403 Forbidden` | `1003` | Đã đăng nhập nhưng thiếu authority RBAC (`CustomAccessDeniedHandler` / `GlobalExceptionHandler`) |
| `404 Not Found` | `1004` | Không tìm thấy tài nguyên hoặc đường dẫn không tồn tại |
| `409 Conflict` | `1005` / `1006` | Trùng lặp dữ liệu (`1005`) hoặc vi phạm quy tắc nghiệp vụ (`1006`) |
| `429 Too Many Requests` | `1009` | Vượt ngưỡng tần suất gọi API (`RateLimitFilter`, kèm header `Retry-After`) |
| `500 Internal Server Error` | `9999` | Lỗi hệ thống chưa phân loại (không lộ stack trace ra client) |

---

## 4. Postman, Newman CLI & Load Testing (`k6`)

- Bộ Collection & hướng dẫn chi tiết từng bước: [HUONG-DAN-TEST.md](postman/HUONG-DAN-TEST.md)
- File Environment mẫu cho Local: [Local.postman_environment.json](postman/Local.postman_environment.json)
- Kịch bản Load Test `k6`: [k6-public-flights.js](../scripts/load-test/k6-public-flights.js)

```powershell
# Chạy load test mặc định (20 VUs trong 30 giây, ngưỡng lỗi < 1%, p95 < 500ms)
k6 run domestic-flight-booking-web-backend/scripts/load-test/k6-public-flights.js
```

---

## 5. Rate Limiting & Chống tấn công cơ bản (`HTTP 429` — mã `1009`)

Backend triển khai `RateLimitFilter` + `RateLimitService` dùng **Redis Lua Script** (tự động fallback sang in-memory khi Redis tạm gián đoạn) và đọc IP thật từ `X-Forwarded-For` / `X-Real-IP` do Nginx chuyển tiếp:

| Nhóm endpoint (`bucket`) | Đường dẫn áp dụng | Ngưỡng mặc định | Biến môi trường ghi đè |
|---|---|---|---|
| `auth` | `POST` `/api/auth/login`, `/register`, `/forgot-password`, `/reset-password`, `/google` | `15` req / `60s` / IP | `RATE_LIMIT_AUTH_MAX`, `RATE_LIMIT_AUTH_WINDOW_SECONDS` |
| `public_search` | `GET` `/api/public/flights/**`, `/api/public/bookings/lookup`, `/api/public/e-tickets/verify` | `60` req / `60s` / IP | `RATE_LIMIT_PUBLIC_SEARCH_MAX`, `RATE_LIMIT_PUBLIC_SEARCH_WINDOW_SECONDS` |
| `booking_mutation` | `POST` `/api/bookings/**` | `30` req / `60s` / IP | `RATE_LIMIT_BOOKING_MUTATION_MAX`, `RATE_LIMIT_BOOKING_MUTATION_WINDOW_SECONDS` |
| `default` | Mọi `/api/**` còn lại (bỏ qua webhook thanh toán VNPay/payOS/callback & `OPTIONS`) | `180` req / `60s` / IP | `RATE_LIMIT_DEFAULT_MAX`, `RATE_LIMIT_DEFAULT_WINDOW_SECONDS` |

- Tắt nhanh khi chạy stress/load test chuyên sâu: đặt `RATE_LIMIT_ENABLED=false`.
- Xem chi tiết kiến trúc, sơ đồ luồng chặn và cách kiểm thử tại [Huong_Dan_Rate_Limiting.md](Huong_Dan_Rate_Limiting.md).
