# BỘ TÀI LIỆU PHÂN TÍCH NGHIỆP VỤ & THIẾT KẾ KỸ THUẬT HỆ THỐNG

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Phương pháp luận:** Phân tích & Thiết kế Hệ thống hướng đối tượng (Design-First Software Engineering)  
**Định dạng Sơ đồ:** Draw.io (`.drawio` — hỗ trợ xem và chỉnh sửa trực tiếp bằng Draw.io Integration Extension trên VS Code / IntelliJ)

---

## 1. Triết lý Tổ chức Tài liệu (Tách biệt Nghiệp vụ & Kỹ thuật)

Để phản ánh đúng quy trình **Phân tích Nghiệp vụ trước → Thiết kế Kỹ thuật sau → Lập trình sau cùng**, toàn bộ tài liệu và sơ đồ trong thư mục `tai-lieu-thiet-ke/` được chia thành **2 Nhóm độc lập** theo đúng chuẩn Công nghệ Phần mềm:

1. **Nhóm 1 — `01_Phan_Tich_Nghiep_Vu/` (Business Specification — Phân tích Yêu cầu & Đặc tả Nghiệp vụ):**
   - **Trả lời câu hỏi:** *Hệ thống phục vụ ai, phải cung cấp những chức năng gì, quy trình nghiệp vụ diễn ra như thế nào và bắt buộc tuân thủ những quy tắc nghiệp vụ (`Business Rules`) nào?*
   - **Nguyên tắc:** Sử dụng 100% ngôn ngữ nghiệp vụ hàng không và trải nghiệm người dùng; không chứa chi tiết cài đặt kỹ thuật hay mã nguồn.
2. **Nhóm 2 — `02_Thiet_Ke_Ky_Thuat/` (Technical Specification — Đặc tả Kỹ thuật & Thiết kế Hệ thống):**
   - **Trả lời câu hỏi:** *Hệ thống được kiến trúc ra sao, tổ chức cơ sở dữ liệu thế nào, phân quyền bảo mật, thiết kế lớp, giao thức WebAPI và thuật toán chống đặt trùng ghế hoạt động như thế nào để hiện thực hóa Nhóm 1?*

---

## 2. Cấu trúc Thư mục Tổng thể

```text
tai-lieu-thiet-ke/
├── README.md                                                     # Mục lục tổng hợp bộ Tài liệu Phân tích & Thiết kế
│
├── 01_Phan_Tich_Nghiep_Vu/                                       # NHÓM 1: ĐẶC TẢ NGHIỆP VỤ (BUSINESS SPECIFICATION)
│   ├── 01_Tong_Quan_Va_Phan_Tich_Actor.md                        # Bối cảnh bài toán & Phân tích 6 Tác nhân (Actor Analysis)
│   ├── 02_Dac_Ta_Yeu_Cau_FR_NFR.md                               # Đặc tả Yêu cầu Chức năng (FR) & Phi chức năng (NFR)
│   ├── 03_Quy_Tac_Nghiep_Vu_Business_Rules.md                    # Danh mục Quy tắc Nghiệp vụ chuẩn hóa (BR-MD, BR-FLT, BR-BK, BR-HOLD, BR-PAY...)
│   ├── 04_So_Do_Chuc_Nang.drawio                                 # Sơ đồ Phân rã Chức năng (BFD — 4 Tabs)
│   ├── 05_So_Do_Use_Case.drawio                                  # Sơ đồ Use Case chuẩn UML 2.5 (5 Tabs)
│   ├── 06_Dac_Ta_Use_Case/                                       # Đặc tả chi tiết từng Use Case theo 3 giai đoạn nghiệp vụ
│   │   ├── Phase_1_Use_Case_Specification.md
│   │   ├── Phase_2_Use_Case_Specification.md
│   │   └── Phase_3_Use_Case_Specification.md
│   └── 07_So_Do_Activity_Nghiep_Vu.drawio                        # Sơ đồ Hoạt động Nghiệp vụ (Business Activity Diagram — 7 Tabs)
│
└── 02_Thiet_Ke_Ky_Thuat/                                         # NHÓM 2: ĐẶC TẢ KỸ THUẬT (TECHNICAL SPECIFICATION)
    ├── 01_So_Do_Kien_Truc_WebAPI.drawio                          # Sơ đồ Kiến trúc Thành phần Đa tầng & Pipeline Phân quyền (2 Tabs)
    ├── 02_Thiet_Ke_Kien_Truc_Backend_Frontend.md                 # Thiết kế Kiến trúc Phân tầng Backend (Spring Boot) & Frontend (Angular)
    ├── 03_So_Do_ERD.drawio                                       # Sơ đồ Thực thể Liên kết ERD (34 Bảng Native Table nối dòng PK–FK — 5 Tabs)
    ├── 04_Thiet_Ke_Co_So_Du_Lieu.md                              # Đặc tả Từ điển CSDL 34 bảng PostgreSQL & 5 Không gian khóa Redis
    ├── 05_Ma_Tran_Phan_Quyen_RBAC.md                             # Ma trận Phân quyền Vai trò & Quyền hạn (Role–Permission Matrix)
    ├── 06_Dac_Ta_WebAPI.md                                       # Đặc tả RESTful WebAPI (3 vùng URL, Envelope, Mã lỗi, 14 nhóm Endpoint)
    ├── 07_So_Do_Class_Diagram.drawio                             # Sơ đồ Lớp Thiết kế Chi tiết nối từ Controller xuống Entity (8 Tabs)
    ├── 08_So_Do_Sequence_Ky_Thuat.drawio                         # Sơ đồ Tuần tự Kỹ thuật (Technical Sequence Diagram — 8 Tabs)
    ├── 09_So_Do_Thuat_Toan_Chong_Trung_Ghe.drawio                # Lưu đồ Thuật toán Chống đặt trùng ghế 3 tầng & Job thu hồi 15p (2 Tabs)
    └── 10_Dac_Ta_Su_Kien_Gui_Mail.md                             # Đặc tả sự kiện gửi email giao dịch (E01–E09, E04 không làm) & thiết kế listener
```

---

## 3. Danh mục Chi tiết Nhóm 1 — Đặc tả Nghiệp vụ (`01_Phan_Tich_Nghiep_Vu`)

| Mã số | Tên Tài liệu / Sơ đồ | Định dạng | Nội dung Trọng tâm |
| :---: | :--- | :---: | :--- |
| `01` | [01_Tong_Quan_Va_Phan_Tich_Actor.md](01_Phan_Tich_Nghiep_Vu/01_Tong_Quan_Va_Phan_Tich_Actor.md) | Markdown | Mục tiêu hệ thống, phân tích vai trò và phân cấp kế thừa của 6 Tác nhân (`GUEST`, `CUSTOMER`, `STAFF`, `ADMIN`, `PAYMENT GATEWAY`, `SYSTEM`). |
| `02` | [02_Dac_Ta_Yeu_Cau_FR_NFR.md](01_Phan_Tich_Nghiep_Vu/02_Dac_Ta_Yeu_Cau_FR_NFR.md) | Markdown | Đặc tả 33 nhóm Yêu cầu Chức năng (`FR`) xuyên suốt 5 phân hệ và 13 nhóm Yêu cầu Phi chức năng (`NFR`). |
| `03` | [03_Quy_Tac_Nghiep_Vu_Business_Rules.md](01_Phan_Tich_Nghiep_Vu/03_Quy_Tac_Nghiep_Vu_Business_Rules.md) | Markdown | Chuẩn hóa 20 mã Quy tắc Nghiệp vụ (`BR-MD`, `BR-FLT`, `BR-FFR`, `BR-INV`, `BR-SRCH`, `BR-PSG`, `BR-BK`, `BR-HOLD`, `BR-PAY`, `BR-TKT`). |
| `04` | [04_So_Do_Chuc_Nang.drawio](01_Phan_Tich_Nghiep_Vu/04_So_Do_Chuc_Nang.drawio) | Draw.io (5 Tabs) | Sơ đồ Phân rã Chức năng (BFD) cây xương cá: Tổng quát toàn hệ thống, 3 cụm Phase 1–3 và cụm Hỗ trợ Trực tuyến Realtime & Thông báo Chat. |
| `05` | [05_So_Do_Use_Case.drawio](01_Phan_Tich_Nghiep_Vu/05_So_Do_Use_Case.drawio) | Draw.io (6 Tabs) | Sơ đồ Use Case chuẩn UML 2.5 (1 Tab Tổng quát + 5 Tab Cụm chức năng gồm Chat Realtime & Thông báo), bố cục 4 cột chống cắt dây, phân màu rõ `<<include>>` và `<<extend>>`. |
| `06` | [Phase_1_Use_Case_Specification.md](01_Phan_Tich_Nghiep_Vu/06_Dac_Ta_Use_Case/Phase_1_Use_Case_Specification.md)<br>[Phase_2_Use_Case_Specification.md](01_Phan_Tich_Nghiep_Vu/06_Dac_Ta_Use_Case/Phase_2_Use_Case_Specification.md)<br>[Phase_3_Use_Case_Specification.md](01_Phan_Tich_Nghiep_Vu/06_Dac_Ta_Use_Case/Phase_3_Use_Case_Specification.md) | Markdown | Đặc tả chi tiết 125 Use Case của toàn bộ dự án (bao gồm `CHAT-01..06` Hỗ trợ Trực tuyến & Thông báo Chat). |
| `07` | [07_So_Do_Activity_Nghiep_Vu.drawio](01_Phan_Tich_Nghiep_Vu/07_So_Do_Activity_Nghiep_Vu.drawio) | Draw.io (8 Tabs) | **Sơ đồ Hoạt động Nghiệp vụ thuần túy (Business Activity Diagram)**: Chia làn theo Tác nhân & Hệ thống VinaFly, kiểm tra các nút điều kiện theo đúng mã `BR-*` (Mẫu CRUD, Lập lịch & Mở bán chuyến bay, Tìm kiếm & Đặt vé 4 bước, Giữ ghế 15p, Thanh toán, Thanh toán lại, Hủy đơn & Xác thực QR, Hỗ trợ Trực tuyến Realtime & Thông báo Chat). |

---

## 4. Danh mục Chi tiết Nhóm 2 — Đặc tả Kỹ thuật (`02_Thiet_Ke_Ky_Thuat`)

| Mã số | Tên Tài liệu / Sơ đồ | Định dạng | Nội dung Trọng tâm |
| :---: | :--- | :---: | :--- |
| `01` | [01_So_Do_Kien_Truc_WebAPI.drawio](02_Thiet_Ke_Ky_Thuat/01_So_Do_Kien_Truc_WebAPI.drawio) | Draw.io (3 Tabs) | Tab 1: Kiến trúc Đa tầng (`Client` ↔ `REST API` ↔ `Spring Boot` ↔ `Data & Cloud`) · Tab 2: Pipeline Phân quyền đa lớp 7 bước · Tab 3: Kiến trúc Chat Realtime WebSocket STOMP & Nginx Reverse Proxy (`location ^~ /ws`). |
| `02` | [02_Thiet_Ke_Kien_Truc_Backend_Frontend.md](02_Thiet_Ke_Ky_Thuat/02_Thiet_Ke_Kien_Truc_Backend_Frontend.md) | Markdown | Thiết kế kiến trúc 3-Layer Backend, mẫu Template Method (`BaseCrud*`), bảo mật Slim JWT + Redis RBAC, Hybrid REST + WebSocket STOMP + Nginx Proxy, kiến trúc Standalone + Signals Frontend. |
| `03` | [03_So_Do_ERD.drawio](02_Thiet_Ke_Ky_Thuat/03_So_Do_ERD.drawio) | Draw.io (6 Tabs) | Sơ đồ Thực thể Liên kết ERD chuẩn Crow's Foot dùng Draw.io Native ER Table cho 36 bảng PostgreSQL (gồm Tab 6 cho `chat_conversations`, `chat_messages`, `notifications`). |
| `04` | [04_Thiet_Ke_Co_So_Du_Lieu.md](02_Thiet_Ke_Ky_Thuat/04_Thiet_Ke_Co_So_Du_Lieu.md) | Markdown | Từ điển dữ liệu chi tiết 36 bảng PostgreSQL (6 nhóm A, B, C, D, F, G — Flyway `V1`–`V29`), ma trận quan hệ khóa ngoại và 6 không gian khóa Redis. |
| `05` | [05_Ma_Tran_Phan_Quyen_RBAC.md](02_Thiet_Ke_Ky_Thuat/05_Ma_Tran_Phan_Quyen_RBAC.md) | Markdown | Ma trận ánh xạ 3 Vai trò (`CUSTOMER`, `STAFF`, `ADMIN`) và Khách vãng lai (`GUEST`) với toàn bộ danh mục Quyền hạn (`permissions`, gồm 4 quyền `CHAT_*`). |
| `06` | [06_Dac_Ta_WebAPI.md](02_Thiet_Ke_Ky_Thuat/06_Dac_Ta_WebAPI.md) | Markdown | Phân vùng 3 URL (`/api/public/**`, `/api/admin/**`, `/api/**`), khung `ApiResponse<T>` / `PageData<T>`, bảng mã lỗi `ErrorCode`, 15 nhóm Endpoint REST & giao thức WebSocket STOMP `/ws`. |
| `07` | [07_So_Do_Class_Diagram.drawio](02_Thiet_Ke_Ky_Thuat/07_So_Do_Class_Diagram.drawio) | Draw.io (9 Tabs) | Sơ đồ Lớp chuẩn UML 2.5 phân tầng ngang từ trên xuống (gồm Tab 9 cho WebSocket STOMP, Chat & Notification). |
| `08` | [08_So_Do_Sequence_Ky_Thuat.drawio](02_Thiet_Ke_Ky_Thuat/08_So_Do_Sequence_Ky_Thuat.drawio) | Draw.io (9 Tabs) | **Sơ đồ Tuần tự Kỹ thuật (Technical Sequence Diagram)**: 9 luồng kỹ thuật cốt lõi (bao gồm Tab 9: Chat Realtime STOMP qua Nginx WS, Thông báo In-app 4 luồng & Chuyển tiếp Hội thoại). |
| `09` | [09_So_Do_Thuat_Toan_Chong_Trung_Ghe.drawio](02_Thiet_Ke_Ky_Thuat/09_So_Do_Thuat_Toan_Chong_Trung_Ghe.drawio) | Draw.io (2 Tabs) | Lưu đồ Thuật toán ISO 5807: Tab 1 — Thuật toán chống đặt trùng ghế 3 tầng (`Redis SET NX EX` + `Conditional Atomic SQL @Version` + `Partial Unique Index`); Tab 2 — Scheduled Job 60s thu hồi ghế & đơn quá hạn 15 phút. |
| `10` | [10_Dac_Ta_Su_Kien_Gui_Mail.md](02_Thiet_Ke_Ky_Thuat/10_Dac_Ta_Su_Kien_Gui_Mail.md) | Markdown | Danh mục sự kiện gửi email giao dịch (E01–E09, trừ E04): người nhận, điểm phát trong code, mẫu thư, cấu hình `MAIL_EVENTS`, thiết kế `@TransactionalEventListener` và lộ trình triển khai. |
