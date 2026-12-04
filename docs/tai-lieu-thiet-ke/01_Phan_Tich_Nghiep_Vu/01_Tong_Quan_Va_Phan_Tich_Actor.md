# TỔNG QUAN HỆ THỐNG & PHÂN TÍCH TÁC NHÂN (BUSINESS OVERVIEW & ACTOR ANALYSIS)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Nhóm tài liệu:** Nhóm 1 — Đặc tả Nghiệp vụ & Phân tích Yêu cầu (Business Specification)

---

## 1. Bối cảnh Bài toán & Mục tiêu Nghiệp vụ

### 1.1 Bối cảnh Bài toán
Hoạt động khai thác và phân phối vé máy bay nội địa đòi hỏi sự phối hợp chặt chẽ giữa nhiều khâu nghiệp vụ: quản lý danh mục hạ tầng hàng không (hãng bay, thành phố, sân bay, đội tàu bay, sơ đồ ghế), lập lịch bay, định giá đa hạng vé theo thời điểm, kiểm soát tồn ghế theo từng chuyến bay, áp dụng khuyến mãi tự động hoặc mã giảm giá (voucher), xử lý đặt chỗ một chiều/khứ hồi, giữ ghế tạm thời trong thời gian chờ thanh toán và phát hành vé điện tử kèm mã QR.

Hệ thống **VinaFly** được phân tích và thiết kế theo phương pháp luận **Thiết kế trước – Lập trình sau (Design-First Software Engineering)** nhằm giải quyết 5 bài toán nghiệp vụ cốt lõi:
1. **Minh bạch hóa công thức tính giá 4 bước:** Tự động suy diễn giá theo độ tuổi hành khách (`Người lớn 100%`, `Trẻ em 75%`, `Em bé 10%`), tự động chọn chương trình khuyến mãi có lợi nhất cho từng chặng bay, kết hợp mã giảm giá từ ví cá nhân cùng phụ thu chọn ghế và hành lý ký gửi.
2. **Đảm bảo tính nhất quán tồn ghế khi nhiều khách đặt cùng lúc:** Mỗi ghế vật lý trên một chuyến bay tại một thời điểm chỉ được phép thuộc về duy nhất một hành khách (đang giữ chỗ tạm thời 15 phút hoặc đã xuất vé).
3. **Tự động thu hồi tài nguyên quá hạn:** Khi đơn đặt vé không được thanh toán trong vòng 15 phút, hệ thống tự động giải phóng ghế về trạng thái trống và hoàn trả mã giảm giá về ví người dùng.
4. **Phân tách rõ ranh giới trách nhiệm giữa các nhóm người dùng:** Tách biệt hoàn toàn giao diện và quyền hạn giữa Khách vãng lai, Khách hàng thành viên, Nhân viên vận hành chuyến bay và Quản trị viên hệ thống.
5. **Hỗ trợ khách hàng trực tuyến thời gian thực (Realtime Customer Support):** Cung cấp kênh Live Chat 2 chiều (tin nhắn văn bản, trích dẫn phản hồi, đính kèm ảnh, thẻ mã đặt chỗ) kết hợp cơ chế tự động phân bổ theo trạng thái trực tuyến, tiếp nhận chống tranh chấp, chuyển tiếp/chuyển giao hội thoại cho nhân viên và phát thông báo In-app tức thời khi có tin nhắn hoặc chuyển tiếp mới.

---

## 2. Phân tích Các Tác nhân (Actors) của Hệ thống

Hệ thống bao gồm **6 tác nhân** (4 tác nhân con người, 1 hệ thống đối tác bên ngoài và 1 tác nhân tự động nội bộ):

| STT | Mã Tác nhân | Tên Tác nhân | Phân loại | Mô tả Vai trò & Phạm vi Tác nghiệp |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `GUEST` | **Khách vãng lai** | Tác nhân chính (Con người) | Người dùng truy cập website công khai chưa đăng nhập. Được phép tìm kiếm chuyến bay một chiều/khứ hồi, xem chi tiết chuyến bay và sơ đồ ghế, xem danh mục hãng bay/thành phố/sân bay, đọc tin tức/khuyến mãi, tra cứu đơn đặt chỗ bằng `Mã đặt chỗ (PNR) + Email` và quét mã QR để kiểm tra tính hợp lệ của vé điện tử. |
| 2 | `CUSTOMER` | **Khách hàng thành viên** | Tác nhân chính (Con người) | Kế thừa toàn bộ khả năng của `GUEST`. Sau khi đăng nhập, được phép quản lý hồ sơ cá nhân, thu thập mã giảm giá vào ví voucher, khởi tạo đơn đặt vé (1–9 hành khách), chọn và giữ ghế tạm thời 15 phút, mua thêm hành lý ký gửi, thanh toán trực tuyến hoặc thanh toán lại khi lỗi, xem/hủy đơn đặt vé của chính mình, xem vé điện tử, **trò chuyện hỗ trợ trực tuyến thời gian thực (Live Chat)** qua widget (gửi tin nhắn, trích dẫn trả lời, đính kèm ảnh, gửi thẻ đặt chỗ) và nhận thông báo hệ thống (bao gồm thông báo khi nhân viên/quản trị viên phản hồi tin nhắn). |
| 3 | `STAFF` | **Nhân viên vận hành** | Tác nhân chính (Con người) | Nhân sự nghiệp vụ hàng không nội bộ. Chịu trách nhiệm tra cứu danh mục hạ tầng bay, lập lịch chuyến bay, thiết lập bảng giá chuyến bay, khởi tạo và khóa/mở khóa ghế trên sơ đồ tồn ghế chuyến bay, chuyển trạng thái vận hành chuyến bay (`Lên lịch`, `Đang lên máy bay`, `Hoãn chuyến`, `Đã cất cánh`, `Đã hạ cánh`, `Hủy chuyến`), mở/đóng bán vé, tra cứu đơn đặt vé/giao dịch thanh toán toàn hệ thống, theo dõi Bảng điều khiển vận hành (`Operational Dashboard`), **tiếp nhận, xử lý, phản hồi, trả về hàng chờ và đóng hội thoại hỗ trợ khách hàng thời gian thực**, đồng thời nhận thông báo In-app khi có tin nhắn mới từ khách hàng hoặc khi được `ADMIN` chuyển tiếp hội thoại. |
| 4 | `ADMIN` | **Quản trị viên hệ thống** | Tác nhân chính (Con người) | Cấp quản trị cao nhất, kế thừa khả năng vận hành của `STAFF` và toàn quyền quản trị danh mục nền tảng: quản lý tài khoản người dùng & phân quyền vai trò, quản lý hãng hàng không, thành phố, sân bay, tàu bay, loại ghế, sơ đồ ghế tàu bay, hạng vé, quy định hoàn vé, gói hành lý, chương trình khuyến mãi, mã giảm giá (voucher), chuyên mục & bài viết tin tức, hủy đơn đặt chỗ từ kênh quản trị, xem Bảng điều khiển doanh thu tổng quan (`Overview Dashboard`), **giám sát toàn bộ hộp thư hỗ trợ trực tuyến, phản hồi khách hàng và chuyển tiếp/chuyển giao (`reassign`) hội thoại cho nhân viên hỗ trợ phù hợp** (nhận thông báo In-app khi khách hàng gửi tin nhắn mới). |
| 5 | `PAYMENT GATEWAY` | **Đối tác Cổng Thanh toán** | Tác nhân phụ (Hệ thống ngoài) | Các cổng thanh toán điện tử tích hợp với hệ thống (**VNPay**, **payOS VietQR**). Tiếp nhận yêu cầu thanh toán từ khách hàng, xử lý giao dịch ngân hàng và gửi thông điệp phản hồi xác nhận kết quả giao dịch (`Thành công` / `Thất bại`) về hệ thống VinaFly. |
| 6 | `SYSTEM` | **Tiến trình Hệ thống Tự động** | Tác nhân nội bộ (Thời gian / Sự kiện) | Đại diện cho các quy trình tự động chạy theo định kỳ hoặc theo sự kiện của hệ thống: tự động quét và thu hồi ghế giữ tạm / đơn đặt vé quá hạn 15 phút chưa thanh toán, tự động phát hành vé điện tử ngay khi thanh toán thành công, **tự động phân bổ hội thoại hỗ trợ cho nhân viên đang trực tuyến ít việc nhất (Hybrid Auto-Routing)**, tự động gửi thông báo In-app (đặt vé, chuyến bay, voucher và các sự kiện chat hỗ trợ) & Email theo sự kiện nghiệp vụ và dọn dẹp thông báo cũ quá 90 ngày. |

---

## 3. Sơ đồ Phân cấp Kế thừa giữa các Tác nhân

- **`CUSTOMER` kế thừa (`Generalization ──▷`) từ `GUEST`:** Mọi chức năng tra cứu công khai mà `GUEST` thực hiện được thì `CUSTOMER` đều thực hiện được.
- **`ADMIN` kế thừa (`Generalization ──▷`) từ `STAFF`:** Mọi nghiệp vụ điều hành chuyến bay, bảng giá, tồn ghế và tra cứu vận hành của `STAFF` đều nằm trong tập quyền của `ADMIN`.
- **Nguyên tắc tách biệt nghiệp vụ (Separation of Duties):**
  - `STAFF` và `ADMIN` **không** giữ ghế hộ hoặc thanh toán hộ trên luồng đặt vé cá nhân của `CUSTOMER`.
  - `CUSTOMER` chỉ được phép xem, chỉnh sửa, giữ ghế, thanh toán hoặc hủy các đơn đặt vé và chỉ được truy cập các cuộc hội thoại hỗ trợ do chính tài khoản của mình tạo ra.
  - Trong kênh hỗ trợ trực tuyến: một cuộc hội thoại đang ở trạng thái mở (`OPEN`) do `STAFF A` phụ trách sẽ không cho phép `STAFF B` gửi tin nhắn chéo; chỉ `ADMIN` (quyền `CHAT_SUPPORT_REASSIGN`) mới được phép chuyển tiếp/chuyển giao hội thoại cho nhân viên khác.
