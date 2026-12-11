# Hướng dẫn Unit Test & Code Coverage — VinaFly Backend

Tài liệu quy ước kỹ thuật viết Unit Test và đo lường độ bao phủ mã nguồn (Code Coverage) trên backend `domestic-flight-booking-web-backend`, áp dụng từ tài liệu [huong_dan_unit_test.pdf](tai-lieu-huong-dan/huong_dan_unit_test.pdf) sang hệ sinh thái **Java 17 / JUnit 5 / Mockito / AssertJ / JaCoCo**.

---

## 1. Quy ước Viết Unit Test

1. **Cấu trúc AAA (Arrange - Act - Assert):** Chia rõ 3 phần trong mỗi test method (khởi tạo dữ liệu/mock → gọi hàm kiểm thử → khẳng định kết quả và kiểm tra tương tác).
2. **Nguyên tắc F.I.R.S.T:**
   - **Fast & Independent:** Mọi Unit Test không phụ thuộc PostgreSQL/Redis thật; dùng `Mockito.mock(...)` hoặc tạo đối tượng thuần trong `@BeforeEach`.
   - **Repeatable & Self-validating:** Dùng `assertThat(...)` của AssertJ và `assertThatThrownBy(...)` rõ ràng, không dùng thời gian hệ thống cứng gây flaky test.
3. **Bắt buộc gắn `@DisplayName("...")` (tiếng Việt có dấu):**
   - Đặt trên cả class test và từng test method để giải thích ngắn gọn, rõ ràng nghiệp vụ/hành vi đang kiểm chứng khi đọc báo cáo IDE hoặc CI.
4. **Quy ước đặt tên hàm test (tiếng Việt không dấu theo mẫu 3 phần):**
   - Mẫu: `<tenPhuongThuc>_<dieuKienDauVao>_<ketQuaMongDoi>()`
   - Ngoại lệ: Giữ nguyên các thuật ngữ chuyên ngành / từ khóa kỹ thuật (`XSS`, `HTML`, `JWT`, `Bearer`, `IATA`, `Sort`, `Voucher`, `PageData`, `Pageable`, `SnakeCase`, `Null`, `Empty`, `201Created`, `404`, `409`, ...).
   - Ví dụ chuẩn: `sanitize_chuaTheScript_loaiBoScriptChongXss()`, `claim_hetLuotNhan_nemBusinessExceptionVaKhongLuuUserVoucher()`.
5. **Kiểm thử tham số hóa & Biên:** Với các hàm nghiệp vụ thuần (`FlightPolicy`, `RouteDurationEstimator`), dùng `@ParameterizedTest` + `@CsvSource` để gộp các bộ dữ liệu biên.
6. **Kiểm tra tác dụng phụ (Verify):** Luôn xác nhận hành động không mong muốn không xảy ra khi lỗi nghiệp vụ xảy ra (`verify(repository, never()).save(any())`).
7. **Unit Test Controller:** Khởi tạo trực tiếp Controller với Service mock (xem `AuthControllerUnitTest`) để kiểm tra nhanh HTTP status, envelope `ApiResponse` và trích xuất header.

---

## 2. Cấu hình UTF-8 cho Log Tiếng Việt khi Chạy Test

Để log tiếng Việt không bị lỗi dấu (`?` hoặc mojibake) trên Windows khi chạy Maven Surefire:
- `pom.xml` đã khai báo `project.build.sourceEncoding=UTF-8`, `project.reporting.outputEncoding=UTF-8` và `maven-surefire-plugin` truyền `@{argLine} -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8`.
- `src/test/resources/logback-test.xml` cấu hình rõ `<charset>UTF-8</charset>` cho `ConsoleAppender`.
- Khi chạy trong PowerShell trên Windows, bật UTF-8 cho console trước khi gọi `mvnw.cmd`:

```powershell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
.\domestic-flight-booking-web-backend\mvnw.cmd -s D:\Maven\.m2\settings.xml test -f domestic-flight-booking-web-backend\pom.xml
```

---

## 3. Chạy Test & Xem Báo cáo Code Coverage (JaCoCo)

Dự án đã tích hợp `jacoco-maven-plugin` (`0.8.12`) vào `pom.xml`. Mỗi lần chạy test, Maven tự động:
1. Gắn JaCoCo agent trước pha `test` (kết hợp qua `@{argLine}`).
2. Sinh báo cáo HTML và XML sau khi chạy xong test.

### Chạy 1 lớp test cụ thể

```powershell
.\domestic-flight-booking-web-backend\mvnw.cmd -s D:\Maven\.m2\settings.xml test -f domestic-flight-booking-web-backend\pom.xml -Dtest=VoucherServiceTest
```

### Đường dẫn đọc báo cáo cục bộ

- Báo cáo giao diện HTML: `domestic-flight-booking-web-backend/target/site/jacoco/index.html` (mở trực tiếp bằng trình duyệt để xem % Instruction & Branch Coverage theo từng package/class/dòng code).
- Dữ liệu XML chuẩn (cho CI/tool): `domestic-flight-booking-web-backend/target/site/jacoco/jacoco.xml`.

---

## 4. Tích hợp trên GitHub Actions CI

Trong workflow `.github/workflows/ci.yml`:
- Job `Build & Unit Test (Maven)` chạy `mvn -B test` trên mỗi Push và Pull Request vào `dev` / `main`.
- Sau bước chạy test, workflow tự động tải thư mục `target/site/jacoco` lên làm artifact **`jacoco-coverage-report`** (lưu 14 ngày) để reviewer tải về kiểm tra trực tiếp trên từng Pull Request.
