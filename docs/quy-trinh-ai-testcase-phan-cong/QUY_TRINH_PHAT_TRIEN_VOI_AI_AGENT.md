# Quy Trình Thiết Lập & Phát Triển Phần Mềm Với AI Agent
**Phạm vi áp dụng:** Chuẩn hóa cho dự án **VinaFly** (`domestic-flight-booking-web`) và **mọi dự án phần mềm khác** (cả dự án làm mới từ đầu lẫn dự án vào ngang tiếp quản code có sẵn).  
**Mục tiêu:** Thiết lập công cụ tối ưu nhất cho AI Agent, làm rõ **đầu vào – cách tương tác – đầu ra** ở từng tình huống để AI không đoán mò, hiểu đúng ngữ cảnh, viết code đúng nghiệp vụ và tự kiểm chứng được kết quả.

---

## 1. Bước Chuẩn Bị Nền: Setup Công Cụ Tối Ưu Cho AI Agent (Dùng Cho Mọi Dự Án)

Trước khi bắt đầu bất kỳ dự án nào, cần trang bị cho AI Agent bộ công cụ và cấu trúc chuẩn để AI **đọc ít token hơn, hiểu sâu hơn, sửa ít lỗi hơn và tự kiểm thử được**:

| Hạng mục Setup | Công cụ / Cấu hình | Vai trò & Lợi ích thực tế |
| :--- | :--- | :--- |
| **1. Công cụ đọc/tìm/sửa tốc độ cao** | `agy-fast` MCP + `ripgrep` (`rg`) | Gộp nhiều truy vấn tìm kiếm vào 1 lệnh (`batch_search`), sửa nhiều file nguyên tử (`apply_edits`), đọc nhanh dàn ý file lớn (`quick_outline`), chạy song song nhiều lệnh kiểm tra (`run_checks`) → giảm trễ và tiết kiệm context window. |
| **2. Đồ thị tri thức Codebase** | `codebase-memory-mcp` | Lập chỉ mục toàn bộ dự án (`index_repository`) để AI truy vấn cấu trúc ("ai gọi hàm này?", "sửa hàm này ảnh hưởng tới những màn hình nào?") bằng `search_graph`, `trace_path`, `detect_changes` thay vì grep mò toàn repo. |
| **3. Tra cứu tài liệu mới nhất** | `context7` + `tavily` MCP | Tra cứu tài liệu chính thức của thư viện/SDK đúng theo phiên bản đang cài, tránh việc AI viết cú pháp cũ (deprecated) theo trí nhớ lúc huấn luyện. |
| **4. Công cụ kiểm chứng thực tế** | Chrome DevTools / CDP script (`ui-smoke.mjs`), Postman/Newman, k6, JaCoCo / Vitest Coverage | Cho phép AI tự chạy unit test, đo % độ bao phủ, test API thật và tự mở trình duyệt kiểm tra lỗi Console, Network `>= 400`, tràn giao diện (`375px`, `768px`, `1440px`). |
| **5. Chặn rác & Đóng gói quy trình** | `.antigravityignore` + thư mục `skills/` (`SKILL.md`) | Loại trừ `node_modules/`, `target/`, `dist/`, file build/log khỏi tầm đọc của AI; đóng gói các quy trình chuẩn (debug, tối ưu hiệu năng, review bảo mật, TDD) thành `SKILL.md` để AI tự động tuân thủ. |
| **6. Bộ nhớ liên phiên & Phân vai** | `.antigravity/workspace/` (`PRD`, `ARCHITECTURE`, `TASKS`, `HANDOFF`) & `.antigravity/agents/` | Giữ trí nhớ xuyên suốt qua nhiều phiên làm việc, tách rõ vai trò PM Architect / Dev / QA Reviewer để chống tràn ngữ cảnh. |

---

## 2. Hai Kịch Bản Khởi Tạo Dự Án Thực Tế (Trước Khi Code)

Tùy vào trạng thái thực tế của dự án khi đưa AI Agent vào làm việc, quy trình khởi đầu chia thành **2 nhánh riêng biệt**:

### 2.1 Kịch bản A — Dự án mới từ con số 0 (Greenfield · Chưa có tài liệu, chưa có code)
Khi dự án mới bắt đầu và **chưa hề có sẵn tài liệu đặc tả**, sai lầm phổ biến nhất là gõ một câu prompt ngắn kiểu *"Hãy code cho tôi web bán vé"* khiến AI tự suy diễn toàn bộ nghiệp vụ. Cách làm chuẩn:

1. **Bước 1 — Yêu cầu AI Agent phỏng vấn ngược lại người dùng (Interview-First):**
   - Người dùng chỉ cần nêu ý tưởng ban đầu, đồng thời ra lệnh cho AI **hỏi ngược lại từng nhóm câu hỏi trọng tâm**:
     - Mục tiêu sản phẩm & các nhóm người dùng (Actors) là ai?
     - Đã có tài liệu, bản nháp, giao diện mẫu hoặc ràng buộc công nghệ nào rồi?
     - Những chức năng nào bắt buộc có ngay, những chức năng nào làm sau / cần phát triển thêm?
     - Các quy tắc nghiệp vụ nhạy cảm (tính tiền, tồn kho/giữ chỗ, phân quyền, bảo mật, tải hệ thống)?
2. **Bước 2 — Đồng sáng tạo bộ tài liệu gốc trước khi sinh code:**
   - Từ câu trả lời của người dùng, AI Agent tổng hợp thành bộ đặc tả chuẩn để người dùng rà soát và ký duyệt:
     - `PRD.md` (Tầm nhìn, Actor, Phạm vi từng Phase).
     - `Business_Rules.md` & `Use_Case_Specification.md` (Quy tắc `BR-*` và luồng chuẩn/ngoại lệ của từng Use Case).
     - `Database_Design.md` & `API_Design.md` (Lược đồ bảng, hợp đồng JSON, mã lỗi).
     - Giao diện mẫu (`Prototype HTML` / `Wireframe`) và **Bảng Test Case đối chiếu (`.md` / `.xlsx`)**.
3. **Bước 3 — Khởi tạo "Hiến pháp Dự án" (`GEMINI.md`) & Danh sách việc (`TASKS.md`):**
   - Chốt Tech Stack, kiến trúc phân tầng, quy chuẩn đặt tên, các điều cấm ("không đi đường tắt"), bộ lệnh build/test chuẩn và Definition of Done (DoD).

---

### 2.2 Kịch bản B — Dự án vào ngang / Tiếp quản dự án có sẵn (Brownfield · Đã có code)
Khi nhận bàn giao hoặc nhảy vào giữa chừng một dự án đang chạy (hoặc thiếu tài liệu), **tuyệt đối cấm AI sửa code ngay ở lượt đầu**. Bắt buộc yêu cầu AI thực hiện **4 bước khảo sát chuẩn** dưới đây:

1. **Bước 1 — Khảo sát Codebase & Dựng Đồ thị Tri thức:**
   - Chạy `index_repository` (`codebase-memory-mcp`) để dựng bản đồ toàn bộ module, hàm và phụ thuộc.
   - Đọc cấu trúc thư mục gốc, các file cấu hình phụ thuộc (`pom.xml`, `package.json`, `docker-compose.yml`, `.env.example`, `flyway`/`migrations`) và xem `git log` gần nhất để nắm mạch phát triển hiện tại.
2. **Bước 2 — Nhận diện Công nghệ, Kiến trúc & Quy ước hiện hữu:**
   - AI thống kê chính xác: ngôn ngữ & phiên bản framework đang dùng, mô hình phân tầng (`Controller -> Service -> Repository`), chuẩn trả về API, cơ chế Auth/RBAC, thư viện test hiện có, và chỉ ra các điểm bất nhất / nợ kỹ thuật / rủi ro tiềm ẩn (nếu có).
3. **Bước 3 — Xác minh Cách Chạy Local & Setup Môi trường (Baseline Check):**
   - AI kiểm tra cách bật dịch vụ phụ thuộc (Docker Postgres/Redis), cấu hình biến môi trường, chạy thử lệnh **compile/build** và **chạy toàn bộ test hiện có** để ghi nhận mức nền (*baseline*: bao nhiêu test đang pass/fail, có chạy được server/UI lên không).
4. **Bước 4 — Tái lập Hồ sơ Hiện trạng & Hỏi Xác nhận Phạm vi Phát triển Thêm:**
   - AI tổng hợp lại thành `GEMINI.md` (nếu chưa có), `ARCHITECTURE.md` và `HANDOFF.md` phản ánh đúng code thực tế đang chạy.
   - Sau đó, AI **trình bày tóm tắt hiện trạng cho người dùng** và hỏi rõ: *"Hiện hệ thống đang có X, Y, Z; anh/chị muốn giữ nguyên quy ước nào và cần phát triển thêm hoặc sửa đổi phần nào?"* trước khi bước vào vòng lặp lập kế hoạch và code.

---

## 3. Sơ Đồ Quy Trình Tổng Thể Với AI Agent

```mermaid
flowchart TD
    S0["1. Setup Công cụ Tối ưu cho AI<br/>(agy-fast, codebase-memory, context7, tavily, test & browser tools)"] --> BRANCH{"Trạng thái Dự án?"}

    BRANCH -->|"Dự án mới từ đầu<br/>(Chưa có tài liệu/code)"| GA["Kịch bản A: AI Phỏng vấn ngược Người dùng<br/>→ Đồng sáng tạo PRD, Spec, DB/API, Prototype, GEMINI.md"]
    BRANCH -->|"Dự án vào ngang<br/>(Đã có codebase)"| GB["Kịch bản B: Khảo sát Codebase & Đồ thị<br/>→ Nhận diện Tech Stack & Cách chạy/Build/Test<br/>→ Tái lập Hồ sơ & Hỏi phạm vi làm tiếp"]

    GA --> LOOP1
    GB --> LOOP1

    subgraph DAILY["Vòng Lặp Phát Triển Tính Năng Hằng Ngày"]
        LOOP1["Bước 1: Chuẩn bị Đầu vào & Ngữ cảnh<br/>(Spec, Bảng Test Case .md/.xlsx, TASKS/HANDOFF)"] --> LOOP2["Bước 2: Lập Kế hoạch ở Plan Mode<br/>(Chỉ đọc, chốt thiết kế & Test Case → Người duyệt)"]
        LOOP2 --> LOOP3["Bước 3: Sinh Code & Unit Test<br/>(Migration, DTO/Service, UI, Unit Test bám sát Spec)"]
        LOOP3 --> LOOP4["Bước 4: Kiểm chứng Đa tầng Thực tế<br/>(Compile, Unit Test + Coverage, Postman, Chrome Smoke)"]
        LOOP4 -->|"Fail hoặc Lệch Test Case"| LOOP3
        LOOP4 -->|"Pass 100% DoD"| LOOP5["Bước 5: Đồng bộ Tài liệu & Git/CI<br/>(Cập nhật docs/*.md, HANDOFF, Semantic Commit, CI Gate)"]
    end
```

---

## 4. Đầu Vào — Thao Tác AI — Đầu Ra Trong Vòng Lặp Phát Triển Tính Năng

| Giai đoạn | Đầu vào (Input) | Thao tác & Xử lý của AI Agent | Đầu ra (Output) | Cổng kiểm duyệt (Gate) |
| :--- | :--- | :--- | :--- | :--- |
| **1. Tiếp nhận & Định vị** | • Hiến pháp `GEMINI.md`<br>• Đặc tả Use Case / `FR` / `BR`<br>• Bảng Test Case `.md`/`.xlsx`<br>• `TASKS.md`, `HANDOFF.md` | • Nạp quy tắc từ `GEMINI.md`.<br>• Truy vấn `codebase-memory` & `batch_search` xác định đúng Controller, Service, Migration, Component liên quan. | • Bản tóm tắt phạm vi ảnh hưởng, các file cần sửa và điểm xung đột với logic cũ (nếu có). | AI không tự sửa file khi chưa nắm đủ hợp đồng DB/API/UI. |
| **2. Lập Kế hoạch (Plan Mode)** | • Yêu cầu tính năng hoặc lỗi cụ thể từ Developer (1–2 cụm/lượt). | • Chạy ở **Plan Mode** (cấm ghi file).<br>• Thiết kế chuẩn từ gốc: bảng/cột Migration, DTO `snake_case`, `@PreAuthorize`, UI `OnPush` + Signals và danh sách Test Case phải đạt. | • Kế hoạch triển khai chi tiết từng bước + phương án kiểm thử. | **Con người duyệt Plan** trước khi AI chuyển sang viết code. |
| **3. Sinh Code & Unit Test** | • Plan đã được duyệt.<br>• Quy tắc kiến trúc trong `GEMINI.md`. | • **BE:** Flyway SQL → Entity → DTO/MapStruct → Repository → Service → Controller.<br>• **FE:** Service → Standalone Component (`OnPush`, Signals, CSS tokens, `SanitizeService`).<br>• **Test:** Viết Unit Test bám sát Test Case trong bảng đặc tả. | • Mã nguồn sạch kiến trúc (không lộ Entity, không N+1, không đi đường tắt) + bộ Unit Test đi kèm. | Biên dịch không lỗi, tuân thủ 100% quy tắc đặt tên & bảo mật. |
| **4. Kiểm chứng Đa tầng** | • Mã nguồn + Test vừa viết.<br>• Docker DB/Redis local. | • Chạy `mvnw test` (JaCoCo) & `ng test --watch=false --coverage`.<br>• Chạy Postman/Newman, k6 LoadTest hoặc `ui-smoke.mjs` trên Chrome thật.<br>• Tự soi `git diff`, dọn file tạm, tắt tiến trình nền. | • Báo cáo số liệu chạy thật (`Pass/Fail`, HTTP status, % coverage, 0 lỗi Console/Responsive). | Pass 100% Build + Unit Test + Kiểm thử thực tế (không báo "xong" bằng suy đoán). |
| **5. Đồng bộ & Đóng gói** | • Kết quả kiểm chứng đạt 100% DoD. | • Cập nhật file đặc tả `.md` trong `docs/`, cập nhật `TASKS.md` & `HANDOFF.md`.<br>• Tạo Semantic Commit và mở PR để GitHub Actions CI kiểm tra lại. | • Tài liệu khớp 100% với code, Git sạch, CI báo xanh. | GitHub Actions CI pass toàn bộ trước khi merge/deploy. |

---

## 5. Bộ 3 Mẫu Prompt Chuẩn (Áp Dụng Cho Mọi Dự Án)

### Mẫu 1 — Khi bắt đầu dự án mới từ con số 0 (Chưa có tài liệu)
```text
Tôi muốn xây dựng một dự án mới với ý tưởng ban đầu là: <mô tả ngắn 2-3 câu>.
Hiện tại dự án chưa có tài liệu đặc tả hay mã nguồn nào.
Trước khi thiết kế hay viết bất kỳ dòng code nào, bạn hãy đóng vai PM Architect:
1. Phỏng vấn ngược lại tôi từng nhóm câu hỏi ngắn gọn để làm rõ: đối tượng người dùng, các luồng nghiệp vụ cốt lõi, những phần bắt buộc làm trước vs làm sau, ràng buộc công nghệ/hiệu năng/bảo mật và tài liệu/mẫu giao diện tôi đã có (nếu có).
2. Sau khi tôi trả lời đủ thông tin, hãy giúp tôi lập bộ tài liệu gốc gồm: PRD, Business Rules, Use Case Specification, Database/API Design, Bảng Test Case đối chiếu và file Hiến pháp dự án GEMINI.md để tôi duyệt trước khi bắt đầu code.
```

### Mẫu 2 — Khi vào ngang một dự án có sẵn (Brownfield)
```text
Tôi vừa tiếp nhận / tham gia vào dự án này và chưa nắm hết toàn bộ mã nguồn.
Hãy thực hiện khảo sát toàn diện codebase trước khi sửa bất kỳ file nào:
1. Lập chỉ mục và khảo sát cấu trúc thư mục, git log gần nhất, cấu hình phụ thuộc (pom.xml / package.json / docker-compose).
2. Chỉ ra chính xác: Tech Stack & phiên bản, kiến trúc phân tầng, quy ước API/DB, cơ chế Auth/Phân quyền, thư viện test hiện có và các điểm rủi ro/nợ kỹ thuật đang tồn tại.
3. Kiểm tra cách cài đặt môi trường và chạy thử lệnh build + unit test hiện tại để báo cáo baseline (pass/fail).
4. Tổng hợp thành file GEMINI.md / ARCHITECTURE.md / HANDOFF.md (nếu thiếu hoặc chưa đồng bộ), rồi hỏi lại tôi xem cần phát triển thêm tính năng nào hoặc chỉnh sửa phần nào.
```

### Mẫu 3 — Khi giao triển khai một chức năng cụ thể (Hằng ngày)
```text
[1. MỤC TIÊU]: Triển khai / Nâng cấp chức năng <Tên chức năng>
[2. ĐẦU VÀO]:
- Tuân thủ quy tắc dự án trong: GEMINI.md
- Đối chiếu đặc tả Use Case & Business Rules: <đường dẫn file spec>
- Bắt buộc khớp các Test Case: <mã TC_... trong bảng Test Case>
[3. RÀNG BUỘC]: Không đi đường tắt, giữ nguyên hành vi và test cũ đang pass.
[4. ĐẦU RA & KIỂM CHỨNG]:
- Lập kế hoạch ở Plan Mode để tôi duyệt trước.
- Sau khi duyệt: viết code + Unit Test, chạy compile/test/trình duyệt thật báo cáo rõ số liệu Pass/Fail, rồi cập nhật lại file đặc tả trong docs/ và HANDOFF.md.
```
