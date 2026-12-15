# Phân Chia Công Việc & Quy Trình Phối Hợp Nhóm (Chu Bình — Trần Đức Anh)
**Dự án:** Website Đặt Vé Máy Bay Nội Địa (`domestic-flight-booking-web` — VinaFly)  
**Mục tiêu:** Định nghĩa rõ phạm vi chức năng, phân loại vai trò (`BE` / `FE` / `Fullstack` / `CI/CD`) và quy chế phối hợp song song giữa hai thành viên ngay từ giai đoạn khởi tạo dự án.

---

## 1. Định Hướng Phân Chia Trách Nhiệm Chung

Để hai thành viên triển khai song song mà không bị phụ thuộc chéo hoặc xung đột mã nguồn trên cùng một tệp, công việc được phân tách theo **từng cụm chức năng hoàn chỉnh**:

- **Chu Bình (Kiến trúc tổng thể, Backend Core, Thanh toán/RBAC & DevOps CI/CD):** Phụ trách thiết kế cấu trúc monorepo, lược đồ CSDL chuẩn, bảo mật JWT/Redis, các luồng nghiệp vụ lõi đặt vé – giữ ghế – tính giá – thanh toán đa cổng – vé điện tử, quản trị phân quyền RBAC nâng cao và hạ tầng kiểm thử tự động / triển khai CI/CD.
- **Trần Đức Anh (Frontend Nghiệp vụ & Các Module Mở rộng Fullstack):** Phụ trách hệ thống màn hình danh mục & vận hành chuyến bay cho Admin/Staff, luồng tìm kiếm – chọn ghế – nhập hành khách – quản lý đặt chỗ cho Khách hàng, đồng thời đảm nhận trọn vẹn các phân hệ mở rộng Fullstack gồm nghiệp vụ chuyến bay bổ sung, hệ thống Chat hỗ trợ trực tuyến Realtime và đăng nhập Google OAuth2.

---

## 2. Bảng Phân Chia Công Việc Theo Chức Năng (Kế Hoạch Triển Khai)

| STT | Giai đoạn | Nhóm chức năng | Phạm vi | Nội dung công việc | Phụ trách chính | Phối hợp / Review |
| :---: | :--- | :--- | :---: | :--- | :--- | :--- |
| **1** | **Phase 1** | **Khởi tạo Monorepo, Thiết kế DB & Hợp đồng API** | `BE` + `FE` | Thiết kế kiến trúc monorepo, bộ quy tắc `GEMINI.md`, đặc tả Use Case/FR/NFR, lược đồ CSDL Flyway và hợp đồng API (`snake_case`, `ApiResponse<T>`). | **Chu Bình** | Trần Đức Anh |
| **2** | **Phase 1** | **Xác thực Email/Password, Slim JWT & Redis** | `BE` | Xây dựng đăng ký, đăng nhập, làm mới token (Rotation), đăng xuất thu hồi qua Redis Blacklist/Whitelist, đổi/quên mật khẩu. | **Chu Bình** | Trần Đức Anh |
| **3** | **Phase 1** | **Danh mục Nền (Airlines, Cities, Airports, Aircrafts, SeatTypes, SeatMap, News)** | `BE` | Xây dựng lớp CRUD dùng chung, bộ lọc/tìm kiếm, xóa mềm, lọc XSS HTML, upload ảnh và phân quyền `@PreAuthorize`. | **Chu Bình** | Trần Đức Anh |
| **4** | **Phase 1** | **Design System, Layout & Danh mục Quản trị cơ bản** | `FE` | Dựng bộ token giao diện, Client/Admin Layout, hệ thống màn hình Auth, trang chủ, tin tức, khuyến mãi, CRUD danh mục nền và lớp dữ liệu giả lập `MockRegistry`. | **Chu Bình** | Trần Đức Anh |
| **5** | **Phase 2** | **Hạng vé, Quy định hoàn vé, Hành lý, Chuyến bay, Bảng giá & Tồn ghế** | `BE` | Xây dựng API quản trị & tìm kiếm công khai chuyến bay, quy định giá theo độ tuổi (`100%/75%/10%`), chống chồng lấn hiệu lực giá, tự sinh tồn ghế chuyến bay và seeder dữ liệu mẫu lớn. | **Chu Bình** | Trần Đức Anh |
| **6** | **Phase 2** | **Đồng bộ Loại ghế & 3 màn Danh mục Phase 2** | `FE` | Đồng bộ cột khoang/phụ thu loại ghế, dựng 3 màn quản trị Hạng vé, Quy định hoàn vé, Gói hành lý kèm mock data và unit test. | **Trần Đức Anh** | Chu Bình |
| **7** | **Phase 2** | **Quản trị Chuyến bay, Giá bán & Tồn ghế (Admin & Staff)** | `FE` | Dựng danh sách/form chuyến bay Admin, màn chi tiết & điều hành chuyến bay cho Staff, màn cấu hình bảng giá và khóa/mở khóa tồn ghế chuyến bay. | **Trần Đức Anh** | Chu Bình |
| **8** | **Phase 3** | **Đặt chỗ, Tính giá 4 bước, Giữ ghế chống trùng 3 lớp & Vòng đời Nháp (`DRAFT`)** | `BE` | Triển khai tách đơn nháp `DRAFT` (1 bản nháp/khách, tự hết hạn 24h), giữ ghế 15 phút chống đặt trùng 3 lớp, tính giá Promotion + Voucher + Phụ thu và job thu hồi ghế quá hạn. | **Chu Bình** | Trần Đức Anh |
| **9** | **Phase 3** | **Luồng Tìm chuyến, Chọn ghế, Hành khách & Quản lý Đặt chỗ** | `FE` | Dựng màn kết quả tìm chuyến & so sánh 3 hạng vé, sơ đồ chọn ghế 3-3 theo khoang, form hành khách + hành lý và màn lịch sử/chi tiết/hủy đặt chỗ cho Khách & Admin. | **Trần Đức Anh** | Chu Bình |
| **10** | **Phase 3** | **Thanh toán Đa cổng (VNPay, payOS, Mock), Vé điện tử QR & Email** | `BE` | Tích hợp cổng thanh toán VNPay & payOS VietQR, xử lý callback chống trùng (Idempotency), phát hành vé điện tử kèm mã QR công khai che PII và gửi email theo sự kiện. | **Chu Bình** | Trần Đức Anh |
| **11** | **Phase 3** | **Checkout 3 bước cuối, Thông báo In-app & Báo cáo Doanh thu** | `Fullstack` | Xây dựng API & giao diện chuông thông báo Polling 60s, dựng 3 màn Xem lại đơn – Thanh toán (đồng hồ 15:00) – Xác nhận vé, Dashboard Admin/Staff và Báo cáo doanh thu xuất CSV. | **Chu Bình** | Trần Đức Anh |
| **12** | **Phase 4** | **Chuyến bay Nâng cao, Chuyến bổ sung (≥ 95%) & Bảng giá chi tiết** | `Fullstack` | Siết ràng buộc giờ bay nội địa (chặn qua ngày, chặn `> 4h`, cảnh báo theo tọa độ), khóa lịch sau mở bán, luồng mở chuyến bổ sung khi đạt ngưỡng lấp đầy `≥ 95%`, tách trang bảng giá và lọc ghế trống. | **Trần Đức Anh** | Chu Bình |
| **13** | **Phase 4** | **Hệ thống Chat Hỗ trợ Trực tuyến Realtime (WebSocket STOMP)** | `Fullstack` | Xây dựng nền tảng WebSocket STOMP, tự động phân bổ hội thoại theo trạng thái online Redis, tiếp nhận chống tranh chấp, typing, đã xem, gửi ảnh, thẻ đặt vé, chuyển giao hội thoại và đồng bộ sau mất kết nối. | **Trần Đức Anh** | Chu Bình |
| **14** | **Phase 4** | **Đăng nhập / Đăng ký Google OAuth2 GIS** | `Fullstack` | Tích hợp nút đăng nhập Google trên giao diện Auth, xác thực token phía server, tự tạo/liên kết tài khoản khách hàng và điều hướng thẳng trang chủ. | **Trần Đức Anh** | Chu Bình |
| **15** | **Phase 4** | **Quản trị Phân quyền RBAC Đa vai trò & Thu hồi phiên tức thì** | `Fullstack` | Mở rộng user nhiều vai trò (`N–N`), tạo/sửa/khóa Role & Permission, kiểm soát chống leo thang đặc quyền, nhật ký kiểm toán RBAC và cơ chế Force Logout qua Redis. | **Chu Bình** | Trần Đức Anh |
| **16** | **Xuyên suốt** | **Kiểm thử Tự động, Load Test, Bảo mật & Hạ tầng CI/CD** | `CI/CD` | Thiết lập GitHub Actions chạy Unit Test/Build bắt buộc trước khi deploy, tích hợp báo cáo Coverage, bộ test API Postman/Newman, kịch bản chịu tải k6, Rate Limiting, backup DB tự động và cấu hình HTTPS domain. | **Chu Bình** | Trần Đức Anh |

---

## 3. Quy Trình 2 Người Phối Hợp Song Song (Không Chờ Nhau)

```mermaid
flowchart LR
    DEV["Nhánh dev (Chuẩn tích hợp)"] -->|Tách nhánh| B["Nhánh Chu Bình<br/>feature/be-* / feature/rbac-*"]
    DEV -->|Tách nhánh| DA["Nhánh Đức Anh<br/>feature/fe-* / feature/chat-* / feature/dang-nhap-google"]
    B -->|Tự test + AI QA| PR1["Pull Request + GitHub CI"]
    DA -->|MockRegistry / Live BE + AI QA| PR2["Pull Request + GitHub CI"]
    PR1 -->|Review chéo| DEV
    PR2 -->|Review chéo| DEV
    DEV -->|Đạt DoD theo Phase| MAIN["Nhánh main (Production / Demo)"]
```

4 nguyên tắc phối hợp thực tế giúp nhóm chạy nhanh mà không xung đột code:

1. **Chốt Hợp đồng Trước khi Code (Contract-First & Mock-First):**
   - Hai người thống nhất đặc tả API, lược đồ Database và Prototype HTML trước khi bắt tay vào code.
   - Nhờ lớp giả lập `MockRegistry` trên Frontend, **Đức Anh** dựng và kiểm thử toàn bộ màn hình độc lập trong lúc **Chu Bình** hoàn thiện API Backend; đến giai đoạn tích hợp chỉ cần tắt cờ mock để nối API thật.
2. **Chia Nhánh Theo Chức Năng & Quy Ước Semantic Commit:**
   - Mọi công việc tách từ `dev` sang nhánh `feature/...` hoặc `fix/...`, tuyệt đối không code trực tiếp lên `main`.
   - Commit tuân thủ `<type>(<scope>): <mô tả tiếng Việt>` (`feat`, `fix`, `refactor`, `test`, `docs`, `ci`).
3. **Cổng Kiểm Soát Chung Khi Dùng AI Agent:**
   - Cả hai thành viên cùng dùng chung bộ quy tắc `GEMINI.md` và bảng Test Case `.md` để AI Agent của mỗi người sinh code đồng nhất chuẩn DTO `snake_case`, phân quyền ở Controller và giao diện Angular Standalone + OnPush + Signals.
   - Trước khi mở Pull Request về `dev`, người code phải tự chạy pass toàn bộ Unit Test và để GitHub Actions CI xác nhận xanh.
4. **Đồng Bộ Tài Liệu Khi Đổi Nghiệp Vụ:**
   - Bất kỳ thành viên nào bổ sung hoặc điều chỉnh quy tắc nghiệp vụ đều cập nhật ngay file `.md` đặc tả tương ứng trong thư mục `docs/` để người còn lại và AI Agent nắm đúng ngữ cảnh khi làm tiếp các chức năng liên quan.
