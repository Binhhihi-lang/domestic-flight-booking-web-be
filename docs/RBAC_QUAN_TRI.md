# Đặc tả Quản trị Phân quyền RBAC (V32)

Tài liệu đặc tả nghiệp vụ, lược đồ cơ sở dữ liệu, danh sách API và cơ chế thu hồi phiên tức thì (Force Logout) cho phân hệ RBAC quản trị.

## 1. Kiến trúc & Lược đồ CSDL (`V32__rbac_multi_role_and_admin.sql`)

| Thành phần | Mô tả |
|---|---|
| `user_roles (user_id, role_id)` | Quan hệ nhiều-nhiều giữa người dùng và vai trò (thay thế cột `users.role_id`). Quyền hiệu lực của người dùng = **hợp (union)** quyền đang mở của tất cả vai trò đang mở mà họ sở hữu. |
| `roles.is_system` | Đánh dấu 3 vai trò gốc (`ADMIN`, `STAFF`, `CUSTOMER`): không được xóa, không được đổi tên, không được khóa. |
| `roles.is_active` | Bật/tắt vai trò tùy biến. Khi `is_active = false`, toàn bộ quyền thuộc vai trò đó bị vô hiệu và không thể gán mới cho người dùng. |
| `permissions.is_active` | Bật/tắt quyền trên toàn hệ thống. Khi `is_active = false`, quyền bị loại khỏi authorities của mọi người dùng và không được gán mới cho vai trò. |
| `permissions.is_system` | Đánh dấu quyền hệ thống (`LOGIN`, `LOGOUT`, `PASSWORD_CHANGE_SELF`, `PROFILE_*`, `ROLE_*`, `PERMISSION_UPDATE`, `RBAC_AUDIT_READ`): không được khóa để tránh tự khóa hệ thống quản trị. |
| `rbac_audit_logs` | Nhật ký mọi thao tác thay đổi phân quyền (`actor_id`, `actor_email`, `action`, `target_type`, `target_id`, `detail`, `created_at`). |

### Quyền mới được seed (gán sẵn cho `ADMIN`)
- `ROLE_CREATE`: Tạo vai trò mới.
- `ROLE_UPDATE`: Sửa thông tin, khóa/mở khóa vai trò (đơn lẻ và hàng loạt).
- `ROLE_DELETE`: Xóa vai trò tùy biến khi không còn người dùng.
- `ROLE_ASSIGN_PERMISSION`: Đồng bộ tập quyền của vai trò.
- `PERMISSION_UPDATE`: Khóa/mở khóa quyền (đơn lẻ và hàng loạt).
- `USER_LOCK`: Khóa/mở khóa tài khoản người dùng (đơn lẻ và hàng loạt).
- `USER_ASSIGN_ROLE`: Gán/gỡ/thay vai trò hàng loạt cho người dùng.
- `RBAC_AUDIT_READ`: Xem nhật ký phân quyền.

## 2. Quy tắc nghiệp vụ & Chống leo thang đặc quyền

1. **Nguyên tắc cấp quyền trong phạm vi (`RbacAccessGuard`):**
   - Người không phải `ADMIN` chỉ được cấp/thu hồi những `permission` mà chính họ đang có.
   - Người không phải `ADMIN` chỉ được gán những `role` mà toàn bộ quyền của `role` đó nằm trong tập quyền của họ, và không được gán `ADMIN`.
2. **Bảo vệ tài nguyên hệ thống:**
   - 3 vai trò hệ thống (`ADMIN`, `STAFF`, `CUSTOMER`): không xóa, không đổi tên, không khóa. Riêng `ADMIN` bất biến quyền hạn.
   - Quyền hệ thống (`is_system = true`): không được khóa.
3. **Chống tự khóa & bảo vệ ADMIN cuối cùng:**
   - Không được tự khóa chính mình, không được tự đổi role của chính mình qua bulk, không được tự sửa quyền hoặc tự khóa role mình đang giữ (nếu không phải `ADMIN`).
   - Không được khóa, hạ quyền hoặc gỡ role `ADMIN` khỏi tài khoản `ADMIN` đang hoạt động cuối cùng.
   - Khi gỡ hết vai trò của một user (`mode = REMOVE`), user tự động nhận lại vai trò mặc định `CUSTOMER` (Least Privilege).
   - Không được xóa vai trò đang có người dùng (`countByRoleId > 0`).
4. **Bulk PATCH độc lập từng phần tử:**
   - Giới hạn tối đa 100 phần tử/lần, tự khử trùng `ids`.
   - Trả về `BulkResultResponse`: `{ total, success_count, failed_count, items: [{ id, success, message }] }`. Một phần tử lỗi nghiệp vụ không làm hủy các phần tử hợp lệ khác.

## 3. Cơ chế Force Logout ở lần request tiếp theo

Khi xảy ra bất kỳ thay đổi nào làm thu hẹp quyền hoặc vô hiệu tài khoản (**khóa user, xóa user, đổi role user, khóa role, xóa role, gỡ quyền khỏi role, khóa permission**):
1. **Backend:** `UserDetailsServiceImpl.forceLogout(...)` thực hiện đồng thời 3 bước cho các `userId` bị ảnh hưởng (loại trừ `actorId` khi admin thao tác khóa role/permission để tránh tự đăng xuất chính mình):
   - Xóa cache quyền Redis (`USER_AUTHORITIES:{userId}`).
   - Ghi mốc thu hồi phiên vào Redis (`USER_FORCE_LOGOUT:{userId}` = `revokedAtEpochSec`, TTL = `jwt.access-duration + 60s`).
   - Xóa toàn bộ `RefreshToken` của user trong Redis.
2. **Ở lần request tiếp theo của user bị ảnh hưởng:**
   - `CustomJwtDecoder` kiểm tra `iat <= revokedAtEpochSec` → ném `JwtException` → trả **HTTP 401 (`code: 1002`)**.
   - Nếu Redis không có mốc nhưng user đã bị khóa/xóa trong DB, `UserDetailsServiceImpl.getAuthorities` ném `BadCredentialsException` → trả **HTTP 401 (`code: 1002`)**.
3. **Frontend (`auth.interceptor.ts` + `auth.service.ts`):**
   - Khi gặp **401 (`1002`)** và refresh token thất bại (do đã bị thu hồi) hoặc không có refresh token, hoặc gặp **403 (`1008 ACCOUNT_INACTIVE`)**: gọi `authService.forceLogout(message)` để ngắt WebSocket chat, xóa localStorage, hiển thị thông báo và điều hướng ngay về `/login`.

## 3.1. Chặn đăng nhập khi vai trò bị khóa

- Quyền hiệu lực = hợp quyền của các vai trò **đang mở**. Vai trò `is_active = false` không cấp bất kỳ quyền nào.
- `AuthService.login`, `AuthService.loginWithGoogle` và `AuthService.refresh` kiểm tra user phải còn **ít nhất một vai trò đang mở**; nếu mọi vai trò đều bị khóa → trả **403 (`1008 ACCOUNT_INACTIVE`)** với thông điệp "Tài khoản không còn vai trò đang hoạt động".
- Nhờ vậy không còn tình trạng đăng nhập thành công rồi bị đá ra ngay ở request kế tiếp.
- Người dùng còn một vai trò khác đang mở (ví dụ `CUSTOMER`) vẫn đăng nhập được, nhưng chỉ nhận quyền của vai trò còn mở.

## 3.2. Quy ước thông báo thao tác hàng loạt (Frontend)

`core/utils/bulk-result.ts` chuẩn hóa cả hai hợp đồng bulk (`succeeded/failed` của master data và `items` của RBAC) thành một câu thông báo thống nhất: nêu rõ **hành động + số lượng + đối tượng**.

| Trường hợp | Ví dụ |
|---|---|
| 1 bản ghi thành công | `Đã khóa vai trò "TICKET_MANAGER"` |
| 1 bản ghi thất bại | `Không thể tự khóa tài khoản của chính mình` (chỉ hiện lý do, không kèm "Thành công 0/1") |
| Toàn bộ thành công | `Đã mở khóa 3/3 vai trò` |
| Thất bại một phần | `Đã khóa 2/3 vai trò. Không xử lý được 1: TICKET_MANAGER — Không thể khóa vai trò hệ thống` |
| Thất bại toàn bộ | `Không thể khóa vai trò nào. Chi tiết: TICKET_MANAGER — Không thể khóa vai trò hệ thống` |

## 4. Danh sách Endpoint

| Method | Path | Quyền yêu cầu | Mô tả |
|---|---|---|---|
| `GET` | `/api/admin/roles` | `ROLE_READ` | Danh sách vai trò (mảng trần, có `is_system`, `is_active`) |
| `GET` | `/api/admin/roles/{id}` | `ROLE_READ` | Chi tiết vai trò kèm `user_count` và `permissions[]` |
| `POST` | `/api/admin/roles` | `ROLE_CREATE` | Tạo vai trò mới `{ name, description, permission_ids[] }` |
| `PUT` | `/api/admin/roles/{id}` | `ROLE_UPDATE` | Sửa tên/mô tả vai trò |
| `DELETE` | `/api/admin/roles/{id}` | `ROLE_DELETE` | Xóa vai trò tùy biến chưa có user |
| `PUT` | `/api/admin/roles/{id}/permissions` | `ROLE_ASSIGN_PERMISSION` | Đồng bộ tập quyền của vai trò `{ permission_ids[] }` |
| `PATCH` | `/api/admin/roles/{id}/status` | `ROLE_UPDATE` | Khóa / mở khóa một vai trò `{ is_active }` |
| `PATCH` | `/api/admin/roles/bulk/status` | `ROLE_UPDATE` | Khóa / mở khóa nhiều vai trò `{ ids[], is_active }` |
| `GET` | `/api/admin/permissions` | `ROLE_READ` | Danh sách quyền (lọc `module`, `keyword`, `sort`) |
| `PATCH` | `/api/admin/permissions/{id}/status` | `PERMISSION_UPDATE` | Khóa / mở khóa một quyền `{ is_active }` |
| `PATCH` | `/api/admin/permissions/bulk/status` | `PERMISSION_UPDATE` | Khóa / mở khóa nhiều quyền `{ ids[], is_active }` |
| `PATCH` | `/api/admin/users/{id}/status` | `USER_LOCK` | Khóa / mở khóa một user `{ status: "ACTIVE"\|"INACTIVE" }` |
| `PATCH` | `/api/admin/users/bulk/status` | `USER_LOCK` | Khóa / mở khóa nhiều user `{ ids[], status }` |
| `PATCH` | `/api/admin/users/bulk/roles` | `USER_ASSIGN_ROLE` | Gán/gỡ/thay role hàng loạt `{ ids[], roles[], mode }` |
| `GET` | `/api/admin/rbac-audit-logs` | `RBAC_AUDIT_READ` | Xem nhật ký phân quyền (lọc `action`, `target_type`, phân trang) |
