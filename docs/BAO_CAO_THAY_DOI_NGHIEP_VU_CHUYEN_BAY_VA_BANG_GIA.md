# Báo cáo Thay đổi Nghiệp vụ & Cải tiến Hệ thống: Chuyến bay, Chuyến bổ sung và Bảng giá

- **Dự án:** Hệ thống Đặt Vé Máy Bay Nội Địa (`domestic-flight-booking-web-be` & `domestic-flight-booking-web-frontend`)
- **Ngày tổng hợp:** 02/12/2026
- **Phạm vi:** Tổng hợp đầy đủ 2 đợt nâng cấp nghiệp vụ quản trị chuyến bay, chuyến bay bổ sung và bảng giá vé:
  - **Đợt 1 (đã merge `dev`):** BE `68605d8` (`feature/siết-trạng-thái-và-chuyến-bổ-sung`), FE `98a33ea` (`feature/chuyến-bổ-sung-và-chi-tiết-bảng-giá`).
  - **Đợt 2 (đang chờ duyệt tạo nhánh & push `dev`):** Siết ràng buộc giờ bay, ngưỡng 95%, khóa giờ khi đã mở bán, popup chồng lấn bảng giá phân trang, trang riêng thêm/sửa bảng giá, migration dữ liệu mẫu `V26`, nút bỏ lọc và tối ưu responsive.

---

## 1. Nghiệp vụ Vòng đời & Trạng thái Chuyến bay

### 1.1 Khởi tạo chuyến bay mới (Đợt 1)
- Mọi chuyến bay mới tạo đều bắt buộc khởi tạo ở trạng thái **Nháp (`DRAFT`)** và **Đóng bán (`CLOSED`)**.
- Bỏ ô chọn chuyến bay gốc tự do trên màn tạo chuyến bay thường (`/admin/flights/new`) để tránh tạo sai quan hệ cha–con.
- Số hiệu chuyến bay được tự sinh theo quy ước `<mã hãng><STT>_yyyyMMdd`. Sau khi tạo thành công, hiển thị **Toast thông báo kèm số hiệu** và nút **Sao chép mã**, đồng thời điều hướng thẳng tới trang chi tiết chuyến `/admin/flights/:id`.

### 1.2 Ràng buộc thời gian khởi hành & giờ đến dự kiến (Đợt 2)
Áp dụng đồng thời tại Backend (`FlightService` + `RouteDurationEstimator`) và Frontend (`AdminFlightForm`, `AdminFlightEdit`):

| Tình huống nhập liệu | Mức xử lý | Diễn giải |
|---|---|---|
| Ngày đến trước ngày khởi hành | **Chặn cứng** | Sai logic thời gian |
| Ngày đến khác ngày khởi hành (bay qua ngày, VD: đi 01/12, đến 02/12 hoặc 12/12) | **Chặn cứng** | Chuyến bay nội địa không bay qua ngày |
| Giờ đến ≤ giờ khởi hành | **Chặn cứng** | Giờ đến phải sau giờ khởi hành |
| Thời gian bay > 4 giờ (240 phút) | **Chặn cứng** | Vượt ngưỡng thực tế mọi tuyến nội địa |
| Thời gian bay vượt dự kiến của chặng (> 1,3× thời gian ước tính theo tọa độ sân bay) nhưng ≤ 4 giờ | **Cảnh báo (không chặn)** | Gọi API `GET /api/admin/flights/route-duration`, cảnh báo để kiểm tra lại tránh nhập nhầm |

### 1.3 Chuyển trạng thái vận hành & khóa thông tin sau khi mở bán (Đợt 1 + Đợt 2)
- **Tự động đóng bán:** Khi chuyến chuyển sang `DEPARTED`, `ARRIVED` hoặc `CANCELLED`, hệ thống tự động đặt `sales_status = CLOSED`.
- **Trạng thái kết thúc:** Khi chuyến đã `ARRIVED` hoặc `CANCELLED` thì khóa hoàn toàn chỉnh sửa. Khi đã `DEPARTED` chỉ cho phép cập nhật trạng thái sang `ARRIVED`.
- **Chỉ chuyến đang mở bán (`OPEN`) mới được cập nhật trạng thái vận hành:**
  - Chặn chuyển sang `DELAYED`, `BOARDING`, `DEPARTED` khi `sales_status = CLOSED`.
  - **Ngoại lệ:** Cho phép **Hủy chuyến (`CANCELLED`)** ngay cả khi chuyến chưa mở bán (và cho phép `DEPARTED → ARRIVED`).
- **Khóa giờ khởi hành & giờ đến sau khi mở bán / có khách đặt (Đợt 2):**
  - Khi `sales_status = OPEN` hoặc chuyến đã phát sinh đặt chỗ, Backend và Frontend đều khóa chỉnh sửa `scheduled_departure`, `scheduled_arrival`, hãng bay, chặng bay và tàu bay.
  - Trên màn chi tiết chuyến (`/admin/flights/:id`), khi bấm **Mở bán** hoặc **Mở bán ngay**, hệ thống hiển thị **popup cảnh báo xác nhận** nêu rõ các thông tin lịch trình/chặng/tàu bay sẽ bị khóa sau khi mở bán để quản trị viên rà soát lại.
- **Hướng dẫn quy trình mở bán (Đợt 2):**
  - Trang chi tiết chuyến bổ sung khối **Điều kiện mở bán** (`Đã có bảng giá`, `Tồn ghế`, `Giờ bay hợp lệ`) kèm nút **Thêm bảng giá nhanh** và **Mở bán ngay**.

---

## 2. Nghiệp vụ Chuyến bay Bổ sung (`parent_flight_id`)

### 2.1 Điều kiện mở chuyến bổ sung (Đợt 1 + Đợt 2)
- Chỉ mở chuyến bổ sung từ ngữ cảnh một **chuyến bay gốc cấp 1** (`/admin/flights/new?parent_id=<id>`), không cho lồng nhiều tầng.
- Chuyến gốc phải thỏa mãn đồng thời:
  1. Đang ở trạng thái vận hành `SCHEDULED` hoặc `DELAYED` (chưa `DRAFT`, chưa `DEPARTED`, chưa `ARRIVED`, chưa `CANCELLED`).
  2. Đang **mở bán (`sales_status = OPEN`)**.
  3. Đạt tỷ lệ lấp đầy tối thiểu **95%** (`FlightPolicy.SUPPLEMENTARY_MIN_OCCUPANCY_PERCENT = 95`, tính theo số nguyên không sai số làm tròn).
- **Ràng buộc cố định theo chuyến gốc (cả khi tạo mới và khi sửa):**
  - Khóa cứng **hãng hàng không**, **sân bay đi**, **sân bay đến**, **ngày khởi hành** và **ngày đến** đúng bằng ngày khởi hành của chuyến gốc (`type="time"` cho cả giờ đi và giờ đến).
  - Tự động sinh **số hiệu mới khác hoàn toàn** số hiệu chuyến gốc.
  - Hỗ trợ tùy chọn tự động sao chép bảng giá từ chuyến gốc sang chuyến bổ sung khi tạo.
  - Khi **sửa** chuyến bổ sung đã tồn tại, vẫn giữ ràng buộc cùng hãng/chặng/ngày nhưng không kiểm tra lại ngưỡng 95% của chuyến gốc để tránh kẹt vận hành khi chuyến gốc đã đóng bán/cất cánh.
- **Hiển thị phía Khách hàng:** Chuyến bổ sung được bán như một chuyến bay thương mại bình thường (`FlightSearchResult` không lộ `parent_flight_id`); quan hệ gốc–bổ sung chỉ hiển thị nội bộ trong khu vực Admin/Staff.

### 2.2 Chú thích & điều hướng giữa Chuyến gốc ↔ Chuyến bổ sung (Đợt 1 + Đợt 2)
- **Danh sách chuyến bay (`/admin/flights`):** Hiển thị nhãn `Bổ sung` + `cho <số hiệu chuyến gốc>` ngay dưới số hiệu chuyến bổ sung.
- **Chi tiết chuyến bay bổ sung (`/admin/flights/:id`):** Hiển thị khung chú thích nổi bật kèm nút **Xem chuyến bay gốc →**.
- **Chi tiết chuyến bay gốc (`/admin/flights/:id`):**
  - Hiển thị nút **Xem chuyến bổ sung** ngay trên thanh thao tác đầu trang (1 chuyến: đi thẳng tới chi tiết chuyến con; nhiều chuyến: cuộn tới bảng danh sách chuyến bổ sung).
  - Bảng **Các chuyến bay bổ sung đã mở** có nút **Xem chuyến bổ sung →** ở từng dòng.
- **Form sửa chuyến bổ sung (`/admin/flights/:id/edit`):** Hiển thị banner chú thích chuyến gốc có liên kết bấm sang chuyến gốc.

---

## 3. Dashboard & Bộ lọc Danh sách Chuyến bay

- **Dashboard Admin & Staff (`/admin/dashboard`):**
  - Bổ sung card **Chuyến bay đông khách / Sắp hết chỗ** (`high_demand_flights` lọc theo ngưỡng ≥ 95% lấp đầy).
  - Bấm trực tiếp vào bất kỳ dòng nào trong bảng để mở trang chi tiết chuyến bay (đã bỏ nút `Chi tiết` thừa, giữ lại nút `+ Mở chuyến bổ sung`).
- **Danh sách chuyến bay (`/admin/flights`):**
  - Bổ sung bộ lọc tình trạng chỗ (`LOW_SEATS`, `SOLD_OUT`, `AVAILABLE`) và sắp xếp theo ghế trống / tỷ lệ lấp đầy (`available_seats,asc|desc`, `occupancy,desc`) với native query tối ưu.
  - Bổ sung nút **Bỏ lọc** (hiển thị khi có bất kỳ điều kiện lọc/sắp xếp nào khác mặc định) để đặt lại toàn bộ bộ lọc và query URL trong 1 bấm.

---

## 4. Nghiệp vụ & Giao diện Bảng giá Chuyến bay (`/admin/flight-fares`)

### 4.1 Trang chi tiết riêng & Trang thêm/sửa riêng (Đợt 1 + Đợt 2)
- Bấm vào bất kỳ dòng nào trên bảng giá `/admin/flight-fares` để mở trang chi tiết riêng `/admin/flight-fares/:id` (`AdminFlightFareDetail`), hiển thị đầy đủ giá Người lớn / Trẻ em (75%) / Em bé (10%), khoảng hiệu lực và quy định hoàn vé áp dụng.
- Tách **Thêm / Sửa dòng giá** thành trang riêng (`/admin/flight-fares/new`, `/admin/flight-fares/:id/edit` — `AdminFlightFareForm`).
- Trên trang thêm mới có sẵn khối **Sao chép từ chuyến bay khác** (chọn chuyến nguồn → xem trước các dòng giá → sao chép hàng loạt sang chuyến đích) ngay phía trên form nhập thủ công.

### 4.2 Bộ lọc theo khoảng thời gian & Bỏ lọc (Đợt 2)
- Backend `GET /api/admin/flight-fares` hỗ trợ thêm `valid_from` và `valid_to` (lọc các dòng giá có khoảng hiệu lực `[effective_from, effective_to)` giao với khoảng ngày chọn; chặn nếu `valid_to < valid_from`).
- Frontend thêm 2 ô **Hiệu lực từ ngày** – **Hiệu lực đến ngày** cùng nút **Bỏ lọc** đặt lại toàn bộ bộ lọc (chuyến bay, hạng vé, khoảng ngày).

### 4.3 Xử lý lỗi chồng lấn khoảng hiệu lực có phân trang (Đợt 2)
- Backend trả rõ số lượng dòng giá bị trùng trong thông báo lỗi (`...chồng lấn với N dòng giá khác...`) và bổ sung endpoint phân trang `GET /api/admin/flight-fares/overlaps`.
- Frontend tự động mở **popup danh sách dòng giá bị chồng lấn có phân trang** (`ServerPager`), cho phép bấm **Sửa dòng này** hoặc **Chi tiết** trực tiếp từ popup.

### 4.4 Sửa lỗi hiển thị `Chuyến bay #100006` (Đợt 2)
- Nâng cấp `FlightSearchPicker`: tự động gọi `GET /api/admin/flights/{id}` khi chỉ có `selectedId` (VD: điều hướng qua `?flight_id=...`) để hiển thị đầy đủ `Số hiệu · Chặng · Ngày giờ` thay vì chuỗi fallback `Chuyến bay #<id>`.

---

## 5. Dữ liệu Mẫu & Tối ưu Responsive

- **Migration dữ liệu mẫu riêng (`V26__sample_flight_operation_scenarios.sql`):**
  - Tạo 20 chuyến bay mẫu mang số hiệu `VNA90101` → `VNA90120` bao phủ đầy đủ các kịch bản: lấp đầy `50% / 80% / 94% / 95% / 98% / 100%`, chuyến đã có 1–2 chuyến bổ sung, chuyến `DRAFT` thiếu/đủ giá, `DELAYED` / `BOARDING` / `DEPARTED` / `CANCELLED` / `ARRIVED`, chuyến `SCHEDULED` nhưng đóng bán 97%, chuyến có 40 tuần bảng giá liên tiếp (`VNA90119`) và chuyến có 3 giai đoạn giá (`VNA90120`).
  - Migration an toàn (idempotent): chỉ chạy 1 lần, bỏ qua nếu thiếu dữ liệu nền hoặc dữ liệu mẫu đã tồn tại.
- **Tối ưu Responsive (Desktop 1440px, Tablet 768px, Mobile 375px):**
  - Bộ lọc trên `/admin/flights` và `/admin/flight-fares` tự xếp dọc full-width trên màn nhỏ (`≤ 640px`), không tràn ngang.
  - Các modal danh sách chồng lấn có `max-height: 90vh; overflow-y: auto` và bảng bên trong cuộn ngang độc lập.
  - Ô tìm hành khách, thanh nút thao tác trên chi tiết chuyến và banner chuyến gốc trên form tạo/sửa tự co giãn gọn gàng trên mobile.

---

## 6. Danh sách tệp thay đổi & Kết quả kiểm thử

### Backend (`domestic-flight-booking-web-be`)
- **Đợt 1 (`68605d8`):** `FlightController`, `FlightService`, `FlightRepository`, `FlightSeatRepository`, `FlightDetailResponse`, `FlightMapper`, `DashboardService`, `OverviewDashboardResponse`, `OperationalDashboardResponse`, `FlightServiceTest`, `DashboardServiceTest`.
- **Đợt 2 (chưa commit):** `FlightPolicy` *(mới)*, `RouteDurationEstimator` *(mới)*, `RouteDurationResponse` *(mới)*, `V26__sample_flight_operation_scenarios.sql` *(mới)*, `FlightController`, `FlightService`, `DashboardService`, `FlightFareController`, `FlightFareService`, `FlightFareRepository`, `FlightServiceTest`, `FlightFareServiceTest`, `DashboardServiceTest`.
- **Kết quả test:** `mvnw test` — **220/220 tests PASS** (0 lỗi).

### Frontend (`domestic-flight-booking-web-frontend`)
- **Đợt 1 (`98a33ea`):** `app.routes.ts`, `flight.model.ts`, `dashboard.model.ts`, `flight-admin.service.ts`, `mock-registry.ts`, `checkout-dashboard.mock.ts`, `dashboard.*`, `flights.ts`, `flight-form.ts`, `flight-detail.ts`, `flight-fares.ts`, `flight-fare-detail.ts` *(mới)* và các file `.spec.ts`.
- **Đợt 2 (chưa commit):** `flight-fare-form.ts` *(mới)*, `app.routes.ts`, `flight.model.ts`, `flight-admin.service.ts`, `mock-registry.ts`, `flight-search-picker.ts`, `dashboard.html/ts/css`, `flights.ts`, `flight-form.ts`, `flight-detail.ts`, `flight-edit.ts`, `flight-fares.ts`, `flight-fare-detail.ts` và các file `.spec.ts`.
- **Kết quả build & test:** `ng build --configuration development` **PASS**; `ng test --watch=false` — **48/48 suites (255/255 tests) PASS**; **0 mã màu hex cứng**.
