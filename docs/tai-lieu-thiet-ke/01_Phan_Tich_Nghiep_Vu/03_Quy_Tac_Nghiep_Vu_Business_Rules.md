# ĐẶC TẢ QUY TẮC NGHIỆP VỤ (BUSINESS RULES CATALOG)

**Hệ thống:** Website Đặt Vé Máy Bay Nội Địa (VinaFly)  
**Nhóm tài liệu:** Nhóm 1 — Đặc tả Nghiệp vụ & Phân tích Yêu cầu (Business Specification)  
**Mục đích:** Chuẩn hóa toàn bộ các quy tắc, điều kiện ràng buộc và công thức tính toán nghiệp vụ mà hệ thống bắt buộc phải tuân thủ. Các mã quy tắc (`BR-*`) trong tài liệu này được tham chiếu trực tiếp trên **Đặc tả Use Case** và **Sơ đồ Hoạt động Nghiệp vụ (`07_So_Do_Activity_Nghiep_Vu.drawio`)**.

---

## 1. Nhóm Quy tắc Danh mục Chung & Xóa mềm (`BR-MD`)

| Mã Quy tắc | Tên Quy tắc Nghiệp vụ | Nội dung Quy tắc & Điều kiện Kiểm tra |
| :---: | :--- | :--- |
| `BR-MD-01` | **Tính duy nhất của Mã định danh danh mục** | Mỗi bản ghi danh mục (Email người dùng, Mã hãng bay `airline_code`, Mã thành phố `city_code`, Mã sân bay `airport_code`, Mã tàu bay `aircraft_code`, Mã loại ghế `seat_type_code`, Mã hạng vé `fare_class_code`, Mã khuyến mãi `promotion_code`, Mã voucher `voucher_code`, Tên chuyên mục tin tức) phải là **duy nhất** trong phạm vi các bản ghi chưa bị xóa mềm. |
| `BR-MD-02` | **Quy tắc Xóa mềm (Soft Delete)** | Hệ thống không xóa vật lý dữ liệu danh mục và giao dịch. Khi quản trị viên thực hiện thao tác xóa, bản ghi được đánh dấu đã xóa mềm và ẩn khỏi toàn bộ danh sách tra cứu. |
| `BR-MD-03` | **Chặn xóa danh mục đang được sử dụng** | Không cho phép xóa mềm một bản ghi danh mục nếu bản ghi đó đang được tham chiếu bởi dữ liệu nghiệp vụ khác (ví dụ: không xóa Thành phố đang có Sân bay; không xóa Loại ghế đang gắn trên Sơ đồ ghế tàu bay; không xóa Hạng vé đã phát sinh Giá chuyến bay hoặc Đơn đặt chỗ). |
| `BR-MD-04` | **Quy tắc Bật / Tắt trạng thái hoạt động** | Chỉ các bản ghi danh mục đang ở trạng thái **Đang hoạt động (`ACTIVE`)** mới được hiển thị trên kênh công khai của khách hàng và được phép chọn khi tạo mới chuyến bay hoặc đơn đặt vé. |
| `BR-MD-05` | **Bảo vệ Tài khoản Quản trị viên (`ADMIN`)** | Không cho phép quản trị viên tự khóa hoặc tự xóa tài khoản của chính mình; hệ thống luôn phải duy trì tối thiểu 01 tài khoản `ADMIN` đang hoạt động. |

---

## 2. Nhóm Quy tắc Chuyến bay, Định giá & Tồn ghế (`BR-FLT`, `BR-FFR`, `BR-INV`)

| Mã Quy tắc | Tên Quy tắc Nghiệp vụ | Nội dung Quy tắc & Điều kiện Kiểm tra |
| :---: | :--- | :--- |
| `BR-FLT-01` | **Tính hợp lệ của Tuyến bay & Thời gian bay** | Trên mọi chuyến bay: Sân bay khởi hành phải **khác** Sân bay hạ cánh; Thời gian hạ cánh dự kiến phải **lớn hơn** Thời gian khởi hành dự kiến; Số hiệu chuyến bay (`flight_number`) không được trùng lặp tại cùng một thời điểm khởi hành dự kiến. |
| `BR-FLT-02` | **Điều kiện Mở bán Chuyến bay (`OPEN`)** | Một chuyến bay chỉ được phép chuyển sang trạng thái **Mở bán (`OPEN`)** khi thỏa mãn đồng thời 3 điều kiện: (1) Trạng thái vận hành không phải là `Đã hủy`, `Đã cất cánh` hoặc `Đã hạ cánh`; (2) Đã được khởi tạo sơ đồ tồn ghế chuyến bay và có ít nhất 01 ghế trống; (3) Có ít nhất 01 bảng giá hạng vé đang trong thời gian hiệu lực. |
| `BR-FLT-03` | **Giới hạn chỉnh sửa khi chuyến bay đã có đặt chỗ** | Khi chuyến bay đã phát sinh đơn đặt chỗ của khách hàng, hệ thống không cho phép thay đổi Tuyến bay (Sân bay đi/đến) hoặc đổi sang Tàu bay có sức chứa nhỏ hơn; việc đổi giờ bay hoặc hủy chuyến phải tự động phát thông báo đến toàn bộ khách hàng bị ảnh hưởng. |
| `BR-FFR-01` | **Chống chồng lấn thời gian hiệu lực Giá vé** | Với cùng một Chuyến bay và cùng một Hạng vé (`FareClass`), các khoảng thời gian hiệu lực (`Từ ngày` → `Đến ngày`) của các cấu hình giá **không được phép giao nhau (chồng lấn)** tại bất kỳ thời điểm nào. |
| `BR-FFR-02` | **Công thức suy diễn Giá vé theo Độ tuổi** | Bảng giá chuyến bay lưu mức giá chuẩn của hành khách **Người lớn (`ADULT`)** gồm `Giá vé cơ bản + Thuế phí`. Giá vé của các đối tượng khác được suy diễn tự động:<br>• **Người lớn (`ADULT`):** `100% × (Giá cơ bản + Thuế phí)`<br>• **Trẻ em (`CHILD`):** `75% × (Giá cơ bản + Thuế phí)`<br>• **Em bé (`INFANT`):** `10% × (Giá cơ bản + Thuế phí)` |
| `BR-INV-01` | **Quy tắc Khởi tạo & Khóa ghế chuyến bay** | Sơ đồ tồn ghế của chuyến bay được sao chép từ sơ đồ ghế mẫu của tàu bay khai thác chuyến đó. Nhân viên vận hành chỉ được phép khóa (`BLOCKED`) những ghế đang ở trạng thái **Trống (`AVAILABLE`)**, không được khóa ghế đang được khách giữ (`HOLD`) hoặc đã đặt (`BOOKED`). |

---

## 3. Nhóm Quy tắc Tìm kiếm, Đặt vé, Hành khách & Tính giá 4 Bước (`BR-SRCH`, `BR-PSG`, `BR-BK`)

| Mã Quy tắc | Tên Quy tắc Nghiệp vụ | Nội dung Quy tắc & Điều kiện Kiểm tra |
| :---: | :--- | :--- |
| `BR-SRCH-01` | **Quy tắc Tìm kiếm & Đếm ghế trống** | Kết quả tìm kiếm công khai chỉ trả về các chuyến bay đang **Mở bán (`OPEN`)** và có số lượng ghế trống (`AVAILABLE`) **lớn hơn hoặc bằng** tổng số hành khách chiếm ghế (`Số Người lớn + Số Trẻ em`). Hành khách Em bé (`INFANT`) ngồi cùng Người lớn nên không tính vào số ghế vật lý cần trống. |
| `BR-SRCH-02` | **Quy tắc Hành trình Khứ hồi (`ROUND_TRIP`)** | Với hành trình khứ hồi, ngày bay chiều về phải lớn hơn hoặc bằng ngày bay chiều đi; khi tạo đơn đặt vé khứ hồi, thời gian khởi hành của chuyến bay chiều về phải **sau** thời gian hạ cánh của chuyến bay chiều đi. |
| `BR-PSG-01` | **Giới hạn số lượng & Tỷ lệ Hành khách** | Mỗi đơn đặt vé phải có ít nhất **01 Người lớn (`ADULT`)**; tổng số hành khách chiếm ghế (`Người lớn + Trẻ em`) tối đa là **09 người/đơn**; số lượng **Em bé (`INFANT`) không được vượt quá số lượng Người lớn (`INFANT ≤ ADULT`)** vì mỗi Người lớn chỉ được đi kèm tối đa 01 Em bé. |
| `BR-BK-01` | **Thời hạn Giữ đơn Chờ thanh toán 15 Phút** | Đơn tạo ở bước hành khách có trạng thái **`DRAFT`** (bản nháp) — **không** giữ ghế và **không** chạy đồng hồ. Khi khách bấm "Giữ chỗ và thanh toán" ở bước xem lại, đơn chuyển sang **`PENDING_PAYMENT`** và đồng hồ **15 phút** bắt đầu từ đúng thời điểm đó (hoặc từ `POST /api/bookings/{id}/checkout` nếu không chọn ghế cụ thể). Mỗi khách chỉ có tối đa **một** bản nháp tại một thời điểm. Toàn bộ mức giá và quy định hoàn vé đang hiệu lực được chụp cố định (Price Snapshot) vào đơn tại thời điểm đặt. |
| `BR-BK-02` | **Công thức Tính giá Đơn đặt vé 4 Bước** | Tổng tiền thanh toán (`total_amount`) của đơn đặt vé được tính qua 4 bước:<br>• **Bước 1 (Tổng giá vé cơ bản):** Cộng giá vé của từng hành khách trên từng chặng bay theo tỷ lệ `100% / 75% / 10%`.<br>• **Bước 2 (Khuyến mãi tự động):** Với mỗi dòng vé `Người lớn` và `Trẻ em` (không áp dụng cho `Em bé`), hệ thống tự động chọn 01 chương trình Khuyến mãi đang hiệu lực, khớp phạm vi và có số tiền giảm lớn nhất.<br>• **Bước 3 (Giảm giá Voucher ví cá nhân):** Áp dụng tối đa 01 Voucher từ ví cá nhân của khách nếu giá trị đơn sau khuyến mãi đạt mức tối thiểu (`min_order_amount`) và thỏa mãn phạm vi chuyến bay.<br>• **Bước 4 (Cộng dịch vụ bổ sung):** `Tổng thanh toán = Giá vé cơ bản - Giảm khuyến mãi - Giảm Voucher + Phụ thu chọn ghế + Tiền hành lý ký gửi`. |
| `BR-BK-03` | **Quyền sở hữu Đơn đặt vé & Hủy đơn** | Khách hàng chỉ được xem, cập nhật hành khách/hành lý/ghế/voucher và hủy đơn đặt vé của chính mình. Khi hủy đơn, hệ thống giải phóng toàn bộ ghế đang giữ/đã đặt về trạng thái **Trống (`AVAILABLE`)**, hoàn trả Voucher đang tạm khóa về ví và hủy hiệu lực Vé điện tử (nếu đã phát hành). |

---

## 4. Nhóm Quy tắc Giữ ghế 15 Phút, Thanh toán & Vé điện tử (`BR-HOLD`, `BR-PAY`, `BR-TKT`)

| Mã Quy tắc | Tên Quy tắc Nghiệp vụ | Nội dung Quy tắc & Điều kiện Kiểm tra |
| :---: | :--- | :--- |
| `BR-HOLD-01` | **Độc quyền Giữ ghế & Chống đặt trùng** | Tại mọi thời điểm, một ghế trên một chuyến bay chỉ có thể được giữ (`HOLD`) hoặc đặt thành công (`BOOKED`) bởi **duy nhất một hành khách**. Nếu hai khách hàng cùng bấm chọn một ghế trống tại cùng thời điểm, chỉ người đầu tiên được ghi nhận giữ ghế trong 15 phút; người còn lại nhận thông báo ghế vừa có người chọn. |
| `BR-HOLD-02` | **Đổi ghế & Tự động nhả ghế cũ** | Khi hành khách đã giữ một ghế trên chặng bay nhưng chọn sang ghế trống khác trên cùng chặng, hệ thống tự động nhả ghế cũ về trạng thái **Trống (`AVAILABLE`)**, khóa giữ ghế mới và tính lại tiền phụ thu ghế của đơn đặt vé. |
| `BR-HOLD-03` | **Tự động thu hồi Ghế & Đơn quá hạn 15 phút** | Khi đơn `PENDING_PAYMENT` đã giữ chỗ và vượt quá `payment_expires_at`, hệ thống chuyển sang **Hết hạn (`EXPIRED`)**, giải phóng ghế về **Trống (`AVAILABLE`)** và trả Voucher về **Khả dụng (`AVAILABLE`)**. Bản nháp `DRAFT` không hoạt động quá **24 giờ** cũng chuyển sang `EXPIRED` kèm lý do "Bỏ dở ở bước nhập hành khách". **Mọi đơn đều được giữ lại trong DB để tra cứu/đối soát — cron chỉ đổi trạng thái, không xóa dữ liệu.** |
| `BR-PAY-01` | **Điều kiện Thanh toán & Thanh toán lại (`Retry Payment`)** | Khách hàng chỉ được khởi tạo thanh toán hoặc **Thanh toán lại (`PAY-02`)** khi đơn đặt vé đang ở trạng thái **Chờ thanh toán (`PENDING_PAYMENT`)** và thời hạn 15 phút vẫn còn hiệu lực. Khi thanh toán lại, giao dịch chờ cũ được đóng lại, khách hàng được phép giữ nguyên hoặc đổi sang cổng thanh toán khác mà không bị mất các ghế đang giữ. |
| `BR-PAY-02` | **Chốt đơn & Phát hành Vé điện tử tự động** | Ngay khi nhận được xác nhận thanh toán **Thành công (`SUCCESS`)** hợp lệ từ cổng thanh toán, hệ thống tự động chuyển đơn đặt vé sang **Đã xác nhận (`CONFIRMED`)**, chuyển toàn bộ ghế đang giữ sang **Đã đặt (`BOOKED`)**, chuyển Voucher sang **Đã sử dụng (`USED`)** và tự động phát hành **Vé điện tử (`E-Ticket`)** kèm mã QR riêng cho từng hành khách trên từng chặng bay. |
| `BR-TKT-01` | **Bảo mật Thông tin Cá nhân khi Xác thực QR công khai** | Khi người dùng hoặc nhân viên quét mã QR vé điện tử qua kênh tra cứu công khai, hệ thống hiển thị trạng thái hiệu lực của vé (`Hợp lệ` / `Đã hủy`), thông tin chuyến bay, số ghế và họ tên hành khách, nhưng bắt buộc **ẩn/che một phần thông tin định danh nhạy cảm** (Số CCCD/Hộ chiếu, Số điện thoại, Email). |

---

## 5. Nhóm Quy tắc Hỗ trợ Trực tuyến & Thông báo Chat (`BR-CHAT`)

| Mã Quy tắc | Tên Quy tắc Nghiệp vụ | Nội dung Quy tắc & Điều kiện Kiểm tra |
| :---: | :--- | :--- |
| `BR-CHAT-01` | **Mỗi khách hàng tối đa 01 hội thoại đang hoạt động** | Tại một thời điểm, mỗi tài khoản `CUSTOMER` chỉ được phép có tối đa **01 cuộc hội thoại** ở trạng thái đang chờ (`WAITING`) hoặc đang xử lý (`OPEN`). Nếu khách mở khung chat khi đã có hội thoại đang hoạt động, hệ thống tự động tải lại hội thoại đó thay vì tạo trùng. |
| `BR-CHAT-02` | **Tự động phân bổ (Hybrid Auto-Routing) & Chống tranh chấp tiếp nhận** | Khi khách hàng tạo hội thoại mới: nếu có nhân viên/quản trị viên đang trực tuyến (`online`), hệ thống tự động gán cho người có **ít hội thoại `OPEN` nhất** (hòa thì chọn ngẫu nhiên) và chuyển sang trạng thái `OPEN`; nếu không có ai trực tuyến, hội thoại vào hàng chờ chung `WAITING`. Khi nhiều nhân viên cùng bấm **Tiếp nhận** một hội thoại `WAITING`, chỉ người đầu tiên thành công; người bấm sau nhận thông báo hội thoại đã có người phụ trách. |
| `BR-CHAT-03` | **Kiểm soát quyền gửi tin, trích dẫn & chống gửi tin chéo** | Khách hàng chỉ được xem và gửi tin trong hội thoại của chính mình. Khi hội thoại ở trạng thái `OPEN` và đã gán cho `STAFF A`, nhân viên khác (`STAFF B`) không được gửi tin nhắn chéo vào hội thoại đó; `STAFF A` có thể **Trả về hàng chờ (`release`)** hoặc **Đóng (`close`)**. Tin nhắn trích dẫn (`reply_to_message_id`) chỉ hợp lệ khi tin gốc còn tồn tại, chưa xóa mềm và thuộc cùng cuộc hội thoại. Nội dung văn bản bắt buộc làm sạch thẻ HTML chống XSS trước khi lưu. |
| `BR-CHAT-04` | **Quyền Chuyển tiếp / Chuyển giao Hội thoại (`ADMIN`)** | Chỉ `ADMIN` (sở hữu quyền `CHAT_SUPPORT_REASSIGN`) mới có quyền chuyển tiếp/chuyển giao hội thoại (`WAITING` hoặc `OPEN`) cho một tài khoản `STAFF`/`ADMIN` đang hoạt động. Thao tác chuyển giao tự động cập nhật `assigned_staff_id`, đặt trạng thái `OPEN`, ghi nhận tin nhắn hệ thống (`SYSTEM_NOTICE`) và phát sự kiện realtime tới hộp thư hỗ trợ. |
| `BR-CHAT-05` | **Quy tắc Phát Thông báo In-app cho 4 Luồng Chat** | Hệ thống tự động tạo thông báo In-app (chống trùng theo `dedupe_key` và **không bao giờ tự thông báo cho chính người gửi**) trong 4 tình huống:<br>• **(1) Khách hàng gửi tin nhắn:** Gửi thông báo tới `ADMIN` và `STAFF` đang phụ trách hội thoại (hoặc nhóm hỗ trợ đủ điều kiện nếu hội thoại đang ở hàng chờ `WAITING`).<br>• **(2) `ADMIN` phản hồi khách hàng:** Gửi thông báo tới `CUSTOMER` chủ hội thoại.<br>• **(3) `STAFF` phản hồi khách hàng:** Gửi thông báo tới `CUSTOMER` chủ hội thoại.<br>• **(4) `ADMIN` chuyển tiếp/chuyển giao hội thoại cho nhân viên:** Gửi thông báo tới `STAFF` đích được chỉ định phụ trách. |
