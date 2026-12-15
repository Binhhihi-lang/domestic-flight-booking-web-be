# Thiết kế Chức năng Chat Realtime Hỗ trợ Khách hàng (WebSocket + STOMP)

**Dự án:** Website Đặt Vé Máy Bay Nội Địa (`domestic-flight-booking-web`)  
**Nhánh phát triển:** `feature/realtime-chat-websocket` (cả BE & FE, nhánh gốc `dev`)  
**Phạm vi:** Triển khai đầy đủ 3 Phase — chia thành **3 Commit** độc lập sau khi duyệt thiết kế.  
**Tuân thủ:** `GEMINI.md` (Strict Layering, `ApiResponse<T>`, `PageData<T>`, `snake_case` JSON, Slim JWT + Redis RBAC, Soft Delete, Angular 22 Standalone + Signals + `OnPush`).

---

## 1. Mục tiêu & Bài toán Nghiệp vụ

Xây dựng kênh **Live Chat Hỗ trợ Khách hàng (Customer Support Desk)** thời gian thực giữa:
- **Khách hàng đã đăng nhập (`CUSTOMER`)**: Nhắn tin qua Floating Chat Widget ở góc dưới màn hình, có thể đính kèm ảnh và mã đặt chỗ (`booking_code`) để hỏi về chuyến bay, hành lý, đổi/hoàn vé.
- **Nhân viên hỗ trợ (`STAFF`) & Quản trị viên (`ADMIN`)**: Tiếp nhận và xử lý yêu cầu tại màn hình **Hộp thư Hỗ trợ (Support Inbox)** dạng 3 cột (Danh sách hội thoại | Khung chat realtime | Thông tin khách hàng & đơn đặt vé liên quan).

### Vòng đời một cuộc hội thoại (`status`) — Mô hình Hybrid Auto-Routing
```text
[Khách tạo hội thoại / gửi tin đầu tiên]
          │
          ├── (Có Staff/Admin đang Online trên Redis)
          │         └──► Auto-Assign (ít hội thoại OPEN nhất, hòa thì ngẫu nhiên)
          │                    └──► OPEN (assigned_staff_id = X)
          │
          └── (Không có ai Online — ngoài giờ trực)
                    └──► WAITING (Hàng chờ chung)
                               │
             (Staff/Admin bấm "Tiếp nhận" — Atomic SQL Update)
                               ▼
                         OPEN (assigned_staff_id = X)
                               │
          ┌────────────────────┼────────────────────┐
          ▼                    ▼                    ▼
(Staff bấm "Trả về")  (Admin chuyển giao)   (Staff/Admin "Đóng")
   ──► WAITING        ──► OPEN (staff = Y)      ──► CLOSED
```

---

## 2. Cơ chế Tự động Phân bổ (Hybrid Auto-Routing) & Chống Tranh chấp

Hệ thống kết hợp **tự động phân bổ thông minh** và **chống tranh chấp 3 lớp** để vừa không ai phải tranh nhau trong giờ trực, vừa xử lý an toàn tuyệt đối khi có hội thoại nằm ở hàng chờ:

### 2.1 Tự động phân bổ (Auto-Assign khi có nhân viên Online)
- Khi khách hàng tạo hội thoại mới (`POST /api/chat/conversations`):
  1. Đọc danh sách `STAFF` / `ADMIN` đang trực tuyến từ Redis (`chat:online:staff`).
  2. Nếu có ít nhất 1 nhân viên đang online: Đếm số hội thoại `OPEN` hiện tại của từng người, chọn người có **ít hội thoại đang xử lý nhất** (Least-Busy); nếu nhiều người cùng số lượng thấp nhất thì chọn **ngẫu nhiên**.
  3. Gán thẳng `assigned_staff_id`, đặt `status = 'OPEN'`, tạo 1 `SYSTEM_NOTICE` (*"Hệ thống đã tự động kết nối bạn với nhân viên hỗ trợ..."*), và phát realtime tới `/topic/chat/queue`.
  4. Nếu **không có ai online**: Đặt `status = 'WAITING'` vào hàng chờ chung.

### 2.2 Chống tranh chấp khi Tiếp nhận từ Hàng chờ (Anti-Race-Condition)

### Lớp 1 — Atomic Conditional SQL Update (Quyết định thắng/thua tuyệt đối tại PostgreSQL)
Không đọc entity rồi `if (status == WAITING)` bằng Java thuần (dễ bị race condition), mà chạy trực tiếp câu lệnh nguyên tử tại DB:
```sql
UPDATE chat_conversations
SET assigned_staff_id = :staffId,
    status            = 'OPEN',
    assigned_at       = NOW(),
    version           = version + 1,
    updated_at        = NOW()
WHERE id = :conversationId
  AND status = 'WAITING'
  AND assigned_staff_id IS NULL
  AND is_deleted = false;
```
- PostgreSQL tự khóa dòng (row-level lock) khi chạy `UPDATE`.
- **Người bấm nhanh hơn (dù chỉ 1ms):** câu lệnh trả về `updatedRows = 1` → tiếp nhận thành công.
- **Người bấm chậm hơn:** điều kiện `status = 'WAITING' AND assigned_staff_id IS NULL` không còn đúng → `updatedRows = 0` → Backend trả về lỗi `409 Conflict` (`CONVERSATION_ALREADY_ASSIGNED`) kèm tên nhân viên đã tiếp nhận.

### Lớp 2 — Cập nhật Hàng chờ Realtime qua WebSocket (`/topic/chat/queue`)
- Ngay sau khi Staff A tiếp nhận thành công (`updatedRows = 1`), Backend phát ngay sự kiện `CONVERSATION_ASSIGNED` tới kênh `/topic/chat/queue` (mọi Staff/Admin đang mở Inbox đều subscribe kênh này).
- Màn hình của Staff B và Admin tự động gỡ hội thoại đó khỏi tab **"Chờ tiếp nhận"** và ẩn nút **"Tiếp nhận"** trong vài chục mili-giây.

### Lớp 3 — Chặn gửi tin chéo & Quyền Chuyển giao (Reassign)
- Khi hội thoại đã ở trạng thái `OPEN` và gán cho Staff A:
  - **Staff B** chỉ có thể xem (read-only) hoặc không được phép gửi tin vào hội thoại đang do Staff A phụ trách → tránh cảnh 2 nhân viên cùng trả lời 1 khách gây rối.
  - **ADMIN** (hoặc người có quyền `CHAT_SUPPORT_REASSIGN`) có thêm nút **"Chuyển giao"** để chuyển hội thoại từ Staff A sang Staff B nếu Staff A bận/offline (ghi nhận 1 tin nhắn hệ thống `SYSTEM_NOTICE` vào khung chat).

---

## 3. Kiến trúc Kỹ thuật (Hybrid REST + WebSocket STOMP)

### 3.1 Phân tách trách nhiệm REST vs WebSocket
| Kênh | Nhiệm vụ |
|---|---|
| **REST API (`/api/chat/...`)** | Lấy danh sách hội thoại (`PageData<T>`), tải lịch sử tin nhắn (phân trang), tạo/mở hội thoại, bấm Tiếp nhận (`assign`), Chuyển giao (`reassign`), Đóng (`close`), Upload ảnh đính kèm (tái sử dụng `CloudinaryService`), Đồng bộ tin nhắn bị lỡ sau reconnect (`since_id`). |
| **WebSocket STOMP (`/ws`)** | Đẩy sự kiện tức thời 2 chiều: tin nhắn mới (`MESSAGE_NEW`), trạng thái đang nhập (`TYPING`), đã xem (`READ_RECEIPT`), cập nhật hàng chờ (`CONVERSATION_CREATED`, `CONVERSATION_ASSIGNED`, `CONVERSATION_CLOSED`), trạng thái online của đội hỗ trợ (`STAFF_PRESENCE`). |

### 3.2 Bảo mật & Xác thực STOMP (Slim JWT + Redis RBAC)
Vì Browser `WebSocket` API không hỗ trợ custom `Authorization` header trong bước HTTP Handshake:
1. **HTTP Handshake (`/ws`, `/ws/**`)**: Cho phép đi qua ở `SecurityConfig`, kiểm soát chặt `setAllowedOriginPatterns` từ `app.cors.allowed-origins` trong `WebSocketConfig` (native WebSocket, không dùng SockJS) và dùng chung `JsonMapper` (`SNAKE_CASE`) để payload đồng nhất với REST API. **Tuyệt đối không** truyền JWT trên URL query string.
2. **STOMP `CONNECT` Frame**: Frontend gửi header `Authorization: Bearer <access_token>`.
   - `WebSocketAuthChannelInterceptor` chặn lệnh `CONNECT`:
     - Giải mã JWT bằng `CustomJwtDecoder` sẵn có của dự án.
     - Kiểm tra `jti` trong Redis Blacklist (`InvalidatedToken`).
     - Nạp `CachedAuthorities` từ Redis giống hệt luồng REST API.
     - Gắn `Authentication` (với `Principal.getName() = userId`) vào `StompHeaderAccessor`.
3. **Chống IDOR tại STOMP `SUBSCRIBE` & `SEND`**:
   - Subscribe `/topic/chat/conversations/{id}`: Kiểm tra `currentUser` là chủ hội thoại (`customer_id == currentUserId`) HOẶC có quyền `CHAT_SUPPORT_READ`.
   - Subscribe `/topic/chat/queue`: Bắt buộc có quyền `CHAT_SUPPORT_READ` (`STAFF` / `ADMIN`).
   - Send `/app/chat.send`: Kiểm tra quyền gửi (Customer chỉ gửi được hội thoại của mình; Staff chỉ gửi được hội thoại đã được gán cho mình; Admin có thể gửi nếu đã nhận hoặc tiếp quản).
4. **Chống XSS**: Nội dung tin nhắn dạng `TEXT` được sanitize/strip HTML tags bằng `jsoup` (`Safelist.none()`) phía Backend trước khi lưu DB và broadcast.

### 3.4 Cấu hình Nginx WebSocket Reverse Proxy (`domestic-flight-booking-web-frontend/nginx.conf`)
Khi triển khai qua Docker/Nginx (Frontend và Backend chạy sau Reverse Proxy), Nginx sử dụng `map $http_upgrade $connection_upgrade` và khối `location ^~ /ws` với các chỉ thị nâng cấp HTTP/1.1 WebSocket để duy trì kết nối realtime ổn định:
```nginx
map $http_upgrade $connection_upgrade {
    default upgrade;
    ''      close;
}

server {
    resolver 127.0.0.11 valid=10s ipv6=off;
    set $backend http://backend:8080;

    location ^~ /ws {
        proxy_pass $backend;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection $connection_upgrade;
        proxy_set_header Host $http_host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 60s;
        proxy_read_timeout 3600s;
        proxy_send_timeout 3600s;
        proxy_buffering off;
        proxy_cache off;
    }
}
```
> *Lưu ý:* Ở môi trường local dev (`ng serve`), Angular kết nối qua URL WebSocket đã cấu hình (`ws://localhost:8080/ws` hoặc `proxy.conf.json`); ở môi trường Docker/Production, Frontend kết nối same-origin (`/ws` → `ws://` hoặc `wss://` theo `window.location.protocol`) đi qua khối `location ^~ /ws` của Nginx.

### 3.3 Tận dụng Redis 7.2 sẵn có
- **Presence (Trạng thái Online của Staff/Admin):**
  - Khi Staff/Admin kết nối STOMP (`SessionConnectedEvent`), thêm `userId` vào Redis Key `chat:online:staff` (hoặc key riêng `chat:online:staff:{userId}` với TTL 60s, gia hạn khi nhận heartbeat/message).
  - Khi ngắt kết nối (`SessionDisconnectEvent`), xóa khỏi Redis và broadcast số lượng nhân viên đang trực tới `/topic/chat/presence`.
  - Khách hàng nhìn thấy trạng thái: *"Nhân viên hỗ trợ đang trực tuyến"* (chấm xanh) hoặc *"Hiện ngoài giờ trực — để lại tin nhắn, chúng tôi sẽ phản hồi sớm"*.

---

## 4. Thiết kế Cơ sở dữ liệu (Flyway `V27`, `V28`, `V29`)

### 4.1 Bảng `chat_conversations`
| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGSERIAL` | PRIMARY KEY |
| `customer_id` | `BIGINT` | NOT NULL, FK → `users(id)` |
| `assigned_staff_id` | `BIGINT` | NULLABLE, FK → `users(id)` |
| `booking_id` | `BIGINT` | NULLABLE, FK → `bookings(id)` (ngữ cảnh đơn đặt vé) |
| `status` | `VARCHAR(20)` | NOT NULL DEFAULT `'WAITING'` (`WAITING`, `OPEN`, `CLOSED`) |
| `last_message_preview` | `VARCHAR(255)` | NULLABLE — hiển thị nhanh ở danh sách inbox |
| `last_message_at` | `TIMESTAMPTZ` | NULLABLE — sắp xếp inbox |
| `unread_customer_count` | `INT` | NOT NULL DEFAULT `0` |
| `unread_staff_count` | `INT` | NOT NULL DEFAULT `0` |
| `assigned_at` | `TIMESTAMPTZ` | NULLABLE |
| `closed_at` | `TIMESTAMPTZ` | NULLABLE |
| `closed_by` | `BIGINT` | NULLABLE, FK → `users(id)` |
| `version` | `BIGINT` | NOT NULL DEFAULT `0` (Optimistic Locking `@Version`) |
| `is_deleted` | `BOOLEAN` | NOT NULL DEFAULT `FALSE` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL DEFAULT `NOW()` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL DEFAULT `NOW()` |

**Indexes quan trọng:**
- `idx_chat_conv_customer_status` ON `(customer_id, status)` WHERE `is_deleted = false`
- `idx_chat_conv_queue` ON `(status, last_message_at DESC)` WHERE `is_deleted = false`
- `idx_chat_conv_staff` ON `(assigned_staff_id, status, last_message_at DESC)` WHERE `is_deleted = false`
- **Partial Unique Index chống tạo trùng hội thoại đang mở cho 1 khách:**
  ```sql
  CREATE UNIQUE INDEX uq_chat_conv_one_active_per_customer
      ON chat_conversations (customer_id)
      WHERE status IN ('WAITING', 'OPEN') AND is_deleted = false;
  ```

### 4.2 Bảng `chat_messages`
| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGSERIAL` | PRIMARY KEY |
| `conversation_id` | `BIGINT` | NOT NULL, FK → `chat_conversations(id)` |
| `sender_id` | `BIGINT` | NULLABLE (NULL nếu là `SYSTEM_NOTICE`), FK → `users(id)` |
| `sender_role` | `VARCHAR(20)` | NOT NULL (`CUSTOMER`, `STAFF`, `ADMIN`, `SYSTEM`) |
| `message_type` | `VARCHAR(20)` | NOT NULL DEFAULT `'TEXT'` (`TEXT`, `IMAGE`, `BOOKING_CARD`, `SYSTEM_NOTICE`) |
| `content` | `TEXT` | NOT NULL DEFAULT `''` |
| `attachment_url` | `VARCHAR(500)` | NULLABLE — URL ảnh trên Cloudinary |
| `booking_id` | `BIGINT` | NULLABLE, FK → `bookings(id)` (khi `message_type = 'BOOKING_CARD'`) |
| `reply_to_message_id` | `BIGINT` | NULLABLE, self-FK → `chat_messages(id)`; chỉ tham chiếu tin nhắn còn tồn tại trong cùng hội thoại |
| `is_read` | `BOOLEAN` | NOT NULL DEFAULT `FALSE` |
| `read_at` | `TIMESTAMPTZ` | NULLABLE |
| `is_deleted` | `BOOLEAN` | NOT NULL DEFAULT `FALSE` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL DEFAULT `NOW()` |

**Index quan trọng:**
- `idx_chat_msg_conv_created` ON `(conversation_id, id DESC)` WHERE `is_deleted = false`
- `idx_chat_msg_reply_to` ON `(reply_to_message_id)` WHERE `reply_to_message_id IS NOT NULL` (thêm ở V28)

### 4.3 Seed RBAC Permissions (trong cùng `V27__create_chat_tables.sql`)
| Permission Key | Mô tả | Roles được cấp |
|---|---|---|
| `CHAT_SELF` | Khách hàng tạo hội thoại, nhắn tin, xem lịch sử chat của chính mình | `CUSTOMER` |
| `CHAT_SUPPORT_READ` | Xem hàng chờ và danh sách hội thoại hỗ trợ khách hàng | `STAFF`, `ADMIN` |
| `CHAT_SUPPORT_REPLY` | Tiếp nhận, trả lời và đóng hội thoại hỗ trợ | `STAFF`, `ADMIN` |
| `CHAT_SUPPORT_REASSIGN` | Chuyển giao hội thoại đang xử lý sang nhân viên khác | `ADMIN` |

### 4.4 Tích hợp Thông báo In-app cho 4 Luồng Chat (`V29__add_chat_notification_types.sql`)
Migration `V29__add_chat_notification_types.sql` mở rộng ràng buộc `notifications_type_check` trên bảng `notifications` thêm 2 giá trị `NotificationType` (chỉ phát In-app, không gửi Email):
- `CHAT_MESSAGE`: Thông báo có tin nhắn chat mới.
- `CHAT_CONVERSATION_ASSIGNED`: Thông báo nhân viên được chuyển tiếp/chuyển giao hội thoại hỗ trợ.

| Luồng Thông báo | Loại (`NotificationType`) | Người nhận (không bao giờ tự gửi cho chính mình) | `title` / `body` | `link_url` & `dedupe_key` |
| :--- | :--- | :--- | :--- | :--- |
| **1. Khách hàng gửi tin nhắn** | `CHAT_MESSAGE` | Nếu đã gán: `assignedStaff` + các `ADMIN` đang hoạt động (khử trùng). Nếu `WAITING`: toàn bộ `STAFF` + `ADMIN` đang hoạt động. | `title`: `"Tin nhắn mới từ <customerName>"` | `link_url`: `"/admin/support-chat?conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **2. `ADMIN` trả lời hội thoại** | `CHAT_MESSAGE` | `CUSTOMER` chủ hội thoại | `title`: `"Quản trị viên <adminName> đã trả lời tin nhắn"` | `link_url`: `"/?openChat=1&conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **3. `STAFF` trả lời hội thoại** | `CHAT_MESSAGE` | `CUSTOMER` chủ hội thoại | `title`: `"Nhân viên hỗ trợ <staffName> đã trả lời tin nhắn"` | `link_url`: `"/?openChat=1&conversationId=<id>"`<br>`dedupe_key`: `"chat:msg:<messageId>"` |
| **4. `ADMIN` chuyển tiếp hội thoại cho `STAFF`** | `CHAT_CONVERSATION_ASSIGNED` | `targetStaff` được chỉ định | `title`: `"Bạn được chuyển tiếp cuộc hội thoại hỗ trợ"`<br>`body`: `"<adminName> đã chuyển tiếp hội thoại của khách hàng <customerName> cho bạn."` | `link_url`: `"/admin/support-chat?conversationId=<id>"`<br>`dedupe_key`: `"chat:reassign:<conversationId>:msg:<noticeMessageId>"` |

---

## 5. Đặc tả API & WebSocket Endpoints

### 5.1 REST API (`/api/chat`) — Bọc trong `ApiResponse<T>` & `PageData<T>`

| Method | Endpoint | Quyền (`@PreAuthorize`) | Mô tả |
|---|---|---|---|
| `POST` | `/api/chat/conversations` | `CHAT_SELF` | Khách lấy hội thoại đang mở (`WAITING`/`OPEN`) hoặc tạo mới nếu chưa có (có thể kèm `booking_id`). |
| `GET` | `/api/chat/conversations/me` | `CHAT_SELF` | Khách xem lịch sử các hội thoại của mình (phân trang `PageData`). |
| `GET` | `/api/chat/conversations` | `CHAT_SUPPORT_READ` | Staff/Admin lấy danh sách hội thoại theo filter `tab` (`WAITING` \| `MINE` \| `ALL` \| `CLOSED`), `keyword`, phân trang `PageData`. |
| `GET` | `/api/chat/conversations/{id}` | `CHAT_SELF` hoặc `CHAT_SUPPORT_READ` | Xem chi tiết hội thoại (kèm thông tin khách + tóm tắt đơn vé nếu có). Check chủ sở hữu chống IDOR. |
| `GET` | `/api/chat/conversations/{id}/messages` | `CHAT_SELF` hoặc `CHAT_SUPPORT_READ` | Lấy lịch sử tin nhắn (hỗ trợ `page`, `size` và tham số `after_id` để đồng bộ tin bị lỡ sau reconnect). |
| `POST` | `/api/chat/conversations/{id}/messages` | `CHAT_SELF` hoặc `CHAT_SUPPORT_REPLY` | Gửi tin nhắn; có thể kèm `reply_to_message_id` để trích dẫn tin gốc trong cùng hội thoại. |
| `POST` | `/api/chat/conversations/{id}/assign` | `CHAT_SUPPORT_REPLY` | Staff/Admin bấm **Tiếp nhận** hội thoại `WAITING` (Atomic SQL Update, trả `409` nếu đã có người nhận). |
| `POST` | `/api/chat/conversations/{id}/release` | `CHAT_SUPPORT_REPLY` | Staff đang phụ trách bấm **Trả về hàng chờ** (`OPEN` → `WAITING`, `assigned_staff_id = NULL`). |
| `POST` | `/api/chat/conversations/{id}/reassign` | `CHAT_SUPPORT_REASSIGN` | Admin chuyển giao hội thoại (`WAITING` hoặc `OPEN`) cho `target_staff_id`. |
| `GET` | `/api/chat/agents` | `CHAT_SUPPORT_REASSIGN` | Admin lấy danh sách `STAFF`/`ADMIN` hoạt động kèm trạng thái online & số hội thoại đang xử lý để chọn chuyển giao. |
| `POST` | `/api/chat/conversations/{id}/close` | `CHAT_SUPPORT_REPLY` | Đóng hội thoại (`CLOSED`), phát sự kiện realtime. |
| `POST` | `/api/chat/conversations/{id}/read` | `CHAT_SELF` hoặc `CHAT_SUPPORT_READ` | Đánh dấu đã đọc các tin nhắn từ phía đối diện, reset `unread_*_count = 0`. |
| `GET` | `/api/chat/unread-count` | `CHAT_SELF` hoặc `CHAT_SUPPORT_READ` | Đếm tổng số tin nhắn chat chưa đọc của người dùng hiện tại. |
| `POST` | `/api/chat/attachments` | `CHAT_SELF` hoặc `CHAT_SUPPORT_REPLY` | Upload ảnh đính kèm (jpg/png/webp, tối đa 5MB) lên Cloudinary, trả về `attachment_url`. |
| `GET` | `/api/chat/presence` | Đã đăng nhập | Lấy trạng thái trực tuyến của đội hỗ trợ (`online_staff_count`, `is_support_online`). |

Timestamp chat được serialize từ `LocalDateTime` theo **giờ Việt Nam (UTC+7)**, không có hậu tố múi giờ; backend ép JVM chạy `Asia/Ho_Chi_Minh` khi khởi động, giao diện hiểu giá trị này là giờ Việt Nam và không cộng thêm 7 giờ.

### 5.2 WebSocket STOMP Endpoints (`/ws`)

**Client gửi lên Server (`@MessageMapping`):**
- `/app/chat.send` — Gửi tin nhắn (`conversation_id`, `message_type`, `content`, `attachment_url`, `booking_id`, `client_temp_id`).
- `/app/chat.typing` — Báo trạng thái đang nhập (`conversation_id`, `is_typing: true/false`). Không lưu DB.
- `/app/chat.read` — Báo đã xem (`conversation_id`, `last_read_message_id`).

**Server đẩy xuống Client (Broker Topics):**
- `/topic/chat/conversations/{id}` — Sự kiện bên trong 1 hội thoại:
  - `type: "MESSAGE_NEW"` (tin nhắn mới đã lưu DB)
  - `type: "TYPING"` (`user_id`, `full_name`, `is_typing`)
  - `type: "READ_RECEIPT"` (`reader_id`, `reader_role`, `read_at`)
- `/topic/chat/queue` — Chỉ dành cho `STAFF`/`ADMIN`:
  - `type: "CONVERSATION_CREATED"` (khách mới nhắn vào hàng chờ)
  - `type: "MESSAGE_NEW"` (tin nhắn mới cập nhật preview & badge unread)
  - `type: "CONVERSATION_ASSIGNED"` (ẩn nút tiếp nhận trên màn hình người khác ngay lập tức)
  - `type: "CONVERSATION_RELEASED"` (hội thoại được trả về hàng chờ `WAITING`)
  - `type: "CONVERSATION_CLOSED"` (hội thoại đã đóng)
  - `type: "CONVERSATION_UPDATED"` (cập nhật trạng thái / metadata hội thoại)
- `/topic/chat/presence` — Trạng thái trực tuyến của đội ngũ hỗ trợ (`online_staff_count`, `is_support_online`).

Gửi tin nhắn qua REST hoặc STOMP có thể kèm `reply_to_message_id`. Máy chủ chỉ chấp nhận tin gốc còn tồn tại, không bị xóa và thuộc cùng hội thoại; response và sự kiện `MESSAGE_NEW` trả thêm `reply_to` gồm người gửi, loại tin, nội dung và URL ảnh để hiển thị trích dẫn.

---

## 6. Thiết kế Frontend (Angular 22 + Signals + `@stomp/stompjs`)

- **Thư viện:** `@stomp/stompjs` (native WebSocket, hỗ trợ `reconnectDelay: 5000`, heartbeat `10000ms`, không cần SockJS).
- **Core Services (`src/app/core/chat/`):**
  - `chat-api.service.ts`: Gọi REST API `/api/chat/...`.
  - `chat-socket.service.ts`: Quản lý kết nối STOMP singleton, tự lấy Access Token mới nhất trong `beforeConnect`, expose Angular Signals (`connectionState`, `supportOnlineCount`, `queueEvents`).
- **Customer UI (`src/app/features/chat/`):**
  - `CustomerChatWidgetComponent` (Standalone, `OnPush`): Bong bóng chat nổi góc dưới phải ở layout khách hàng, hiển thị badge số tin chưa đọc, trạng thái online của nhân viên, chọn nhanh đơn đặt vé của tôi để gửi `BOOKING_CARD`, upload ảnh, trích dẫn phản hồi, indicator "nhân viên đang nhập...", hỗ trợ deep-link từ thông báo `/?openChat=1&conversationId=<id>`.
- **Staff / Admin UI (`src/app/features/admin/support-chat/` — route `/admin/support-chat`):**
  - `SupportChatInboxComponent` (Standalone, `OnPush`, lazy-loaded route):
    - Khoảng đệm ngoài cân đối (không dính sát mép khung nhìn).
    - Cột trái: Tab *Chờ tiếp nhận* (có badge) / *Của tôi* / *Tất cả* / *Đã đóng*, thanh tìm kiếm.
    - Cột giữa: Khung tin nhắn realtime, thanh hành động (nút **Tiếp nhận** khi `WAITING`, nút **Trả về hàng chờ**, nút **Chuyển giao** cho Admin, nút **Đóng hội thoại**), ô nhập + gửi ảnh + trích dẫn.
    - Cột phải: Thông tin khách hàng (tên, email, SĐT) + thẻ tóm tắt đơn đặt vé liên quan (`booking_code`, hành trình, trạng thái thanh toán).
    - Hỗ trợ deep-link từ thông báo `/admin/support-chat?conversationId=<id>`.
- **Quy chuẩn UX Bắt buộc cho cả 2 Giao diện Chat:**
  - **Nhấn `Enter` gửi & xóa trắng ô nhập tức thì:** Chặn xuống dòng bằng `event.preventDefault()` (cho phép `Shift+Enter` xuống dòng và bỏ qua khi đang gõ IME `isComposing`), xóa ngay cả Angular Signal và giá trị DOM của ô nhập.
  - **Ẩn thanh cuộn dọc trực quan:** Áp dụng `scrollbar-width: none; -ms-overflow-style: none;` và `::-webkit-scrollbar { display: none; }` cho vùng tin nhắn (vẫn cuộn mượt bằng chuột/cảm ứng).
  - **Tự động cuộn xuống cuối (Auto-scroll):** Tự động cuộn tới tin nhắn mới nhất khi gửi tin, nhận tin realtime hoặc mở/chuyển cuộc hội thoại.
  - **Responsive 3 điểm gãy (`375px`, `768px`, `1440px`):** Không tràn ngang, chuyển đổi mượt giữa danh sách hội thoại và khung chat trên màn hình nhỏ.

---

## 7. Kế hoạch Triển khai 3 Phase = 3 Commit Độc lập

Sau khi tài liệu này được duyệt, quá trình triển khai sẽ thực hiện tuần tự 3 Phase và gom thành **đúng 3 Commit** (mỗi commit đều pass 100% build & unit test theo DoD của `GEMINI.md`):

### Commit 1 — Phase 1: Core Chat Realtime MVP
- **Backend:**
  - Thêm `spring-boot-starter-websocket` vào `pom.xml`.
  - Flyway `V27__create_chat_tables.sql` (2 bảng + indexes + seed 4 permissions RBAC).
  - Entity, Repository (kèm Atomic Conditional Assign query), DTO, MapStruct Mapper, `ChatService`, `ChatController` (REST), `ChatWebSocketController` (STOMP).
  - `WebSocketConfig` + `WebSocketAuthChannelInterceptor` (Slim JWT + Redis Blacklist + `CachedAuthorities` + Anti-IDOR).
- **Frontend:**
  - Cài `@stomp/stompjs`, tạo `ChatApiService` & `ChatSocketService`.
  - Dựng `CustomerChatWidgetComponent` (chat chữ realtime cơ bản) và `SupportChatInboxComponent` (hàng chờ, bấm Tiếp nhận chống tranh chấp, trả lời realtime, đóng hội thoại).
- **Commit message dự kiến:** `feat(chat): triển khai nền tảng chat realtime WebSocket STOMP và luồng tiếp nhận hỗ trợ`

### Commit 2 — Phase 2: Trải nghiệm Chat Chuyên nghiệp (UX & Nghiệp vụ Vé máy bay)
- **Backend & Frontend:**
  - Trạng thái **Đang nhập... (`TYPING`)** và **Đã xem (`READ_RECEIPT`)** realtime.
  - Badge đếm số tin nhắn chưa đọc realtime ở cả 2 phía.
  - Upload & gửi **Ảnh đính kèm** qua Cloudinary (`POST /api/chat/attachments`).
  - Gửi thẻ **Mã đặt chỗ (`BOOKING_CARD`)** và hiển thị Panel thông tin khách + đơn vé ở cột phải của Staff/Admin.
  - Tính năng **Chuyển giao hội thoại (`reassign`)** dành cho `ADMIN` kèm `SYSTEM_NOTICE`.
- **Commit message dự kiến:** `feat(chat): bổ sung typing, đã xem, gửi ảnh, thẻ đặt vé và chuyển giao hội thoại`

### Commit 3 — Phase 3: Độ tin cậy, Presence & Unit Tests
- **Backend & Frontend:**
  - **Redis Staff Presence**: theo dõi nhân viên online/offline theo sự kiện kết nối/ngắt kết nối STOMP và hiển thị trên widget khách hàng.
  - **Reconnect & Sync Missed Messages**: tự động đồng bộ lại tin nhắn bị lỡ (`after_id`) và trạng thái hội thoại mỗi khi WebSocket reconnect sau khi rớt mạng.
  - **Unit Tests đầy đủ**:
    - Backend (JUnit 5 + Mockito): `ChatServiceTest` (test chống tranh chấp `assign`, chống IDOR, đóng/chuyển giao, sanitize XSS), `WebSocketAuthChannelInterceptorTest`.
    - Frontend (Vitest): `chat-socket.service.spec.ts`, `chat-api.service.spec.ts`, component specs.
- **Commit message dự kiến:** `feat(chat): bổ sung trạng thái trực tuyến Redis, đồng bộ sau reconnect và unit test`
