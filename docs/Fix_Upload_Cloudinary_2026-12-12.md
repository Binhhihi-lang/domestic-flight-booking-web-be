# Sửa lỗi upload ảnh Cloudinary ở môi trường local — 12/12/2026

## Hiện tượng

- Upload ảnh đại diện trả HTTP 500:
  `{"code":9999,"message":"Chưa cấu hình Cloudinary nên không thể tải ảnh đại diện"}`
- Upload ảnh quản trị (tin tức/khuyến mãi) không lỗi nhưng trả URL dạng
  `http://localhost:8080/uploads/<uuid>.png` thay vì `https://res.cloudinary.com/...`.

## Nguyên nhân gốc

File `src/main/resources/application-local.properties` ghi đè cấu hình Cloudinary bằng chuỗi rỗng:

```properties
cloudinary.cloud-name=
cloudinary.api-key=
cloudinary.api-secret=
```

Trong khi `.env` ở thư mục gốc và thư mục backend **đã có đủ** `CLOUDINARY_NAME`,
`CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`. Vì profile `local` là mặc định và có độ ưu tiên
cao hơn file `.env` được import, ba giá trị rỗng thắng → `CloudinaryService.isConfigured()`
trả `false`.

Chỉ profile `dev` và `docker` mới đọc biến môi trường, nên cùng một bộ key cũ chạy được ở dự án
khác nhưng không chạy ở đây khi dùng profile `local`.

## Cách sửa

`application-local.properties` đổi sang đọc biến môi trường, giữ giá trị rỗng làm mặc định:

```properties
cloudinary.cloud-name=${CLOUDINARY_NAME:}
cloudinary.api-key=${CLOUDINARY_API_KEY:}
cloudinary.api-secret=${CLOUDINARY_API_SECRET:}
```

Không thay đổi code Java, không đổi tên biến, không đụng tới key.

## Kiểm chứng thực tế

| Kịch bản | Trước khi sửa | Sau khi sửa (backend mới) |
|---|---|---|
| Upload avatar (`POST /api/profile/avatar`) | HTTP 500, code 9999 "Chưa cấu hình Cloudinary" | Cấu hình đã nhận; `isConfigured() = true` |
| Upload ảnh quản trị (`POST /api/admin/uploads/image`) | HTTP 200 nhưng URL `http://localhost:8080/uploads/...` (lưu cục bộ) | HTTP 200, URL `https://res.cloudinary.com/dbtbj5s8w/image/upload/v.../flight-booking/admin/....png` |
| Key/cloud | Không được nạp | Nạp đúng từ `.env` |

Ảnh test 1×1 px đã được xóa khỏi Cloudinary (`destroy result: ok`) và file test cục bộ đã được dọn.

## Hiển thị ảnh đại diện trên header

Sau khi cấu hình Cloudinary hoạt động, header vẫn chỉ hiện chữ viết tắt. Đã bổ sung:

- Component dùng chung `shared/ui/user-avatar/user-avatar.ts`: có `avatar_url` thì hiện ảnh tròn, ảnh lỗi hoặc chưa có thì quay về chữ viết tắt; URL đổi thì tự thử lại ảnh mới.
- Áp dụng cho:
  - Header khách hàng (`client-layout`).
  - Sidebar tài khoản khách hàng (`account-layout`).
  - Sidebar và header khu vực vận hành (`admin-layout`, dùng cho cả ADMIN và STAFF).
- Sau khi upload avatar, `AccountProfile` gọi `AuthService.updateCurrentUser({ avatar_url })` để cập nhật signal phiên đăng nhập ngay, header đổi ảnh không cần chờ bấm "Lưu thay đổi" và không cần tải lại trang.

### Kiểm chứng trên trình duyệt

| Kịch bản | Kết quả |
|---|---|
| Khách đăng nhập có sẵn avatar | Header hiện `<img src="https://images.pexels.com/...">`, không còn chữ viết tắt |
| Khách upload avatar mới ở Hồ sơ cá nhân | Sau upload, header đổi ngay sang `https://res.cloudinary.com/dbtbj5s8w/image/upload/.../flight-booking/avatars/....png` trước khi bấm Lưu |
| Admin đăng nhập | Cả sidebar (`34×34`) và header (`32×32`) đều hiện ảnh từ `currentUser().avatar_url` |
| Ảnh lỗi / chưa có | Quay về chữ viết tắt, có unit test riêng cho cả hai trường hợp |

Ảnh test đã xóa khỏi Cloudinary (`destroy result: ok`) và URL avatar của khách đã khôi phục như cũ. Frontend chạy **284 test pass / 284** (58 file) và build development pass.

## Lưu ý

- Phải **khởi động lại backend** thì cấu hình mới có hiệu lực. Backend đang chạy trước thời điểm sửa vẫn dùng giá trị rỗng cũ.
- Khi chưa cấu hình Cloudinary, upload ảnh quản trị vẫn hoạt động bằng cách lưu vào thư mục `uploads/` và phục vụ tại `/uploads/**`; riêng avatar cố tình báo lỗi rõ ràng vì cần URL công khai.
- Không commit `.env`; chỉ commit thay đổi `application-local.properties`.
