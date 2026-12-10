# Hướng dẫn Backup PostgreSQL trên VPS Datve

## 1. Cấu trúc đường dẫn sử dụng

Thư mục triển khai dự án:

```bash
/root/Datve/
```

Các đường dẫn được sử dụng trong hướng dẫn:

- Docker Compose: `/root/Datve/docker-compose.yml`
- Script backup (giả định): `/root/Datve/scripts/backup-postgres.sh`
- Thư mục lưu backup: `/root/Datve/backups/postgres/`
- Log Cron: `/var/log/vinafly-pg-backup.log`

**Lưu ý:** File README ban đầu chỉ nhắc đến `scripts/backup-postgres.sh`, không đính kèm nội dung script. Vì vậy, hãy xác nhận script thực sự nằm ở `/root/Datve/scripts/backup-postgres.sh`. Script cũng cần chạy lệnh Docker Compose trong đúng thư mục `/root/Datve` (ví dụ có `cd /root/Datve` trước khi gọi Compose).

## 2. Backup thử trước khi deploy bản mới

Đăng nhập VPS bằng tài khoản `root`, sau đó chạy:

```bash
cd /root/Datve
chmod +x scripts/backup-postgres.sh
./scripts/backup-postgres.sh
```

Theo thiết kế của tài liệu ban đầu, file backup chứa cấu trúc bảng và dữ liệu, có dạng:

```text
/root/Datve/backups/postgres/flightbooking_YYYYMMDD_HHMMSS.sql.gz
```

Kiểm tra file đã được tạo:

```bash
ls -lh /root/Datve/backups/postgres/
```

Nếu tên database hoặc user PostgreSQL khác giá trị mặc định trong script, truyền biến môi trường theo đúng cấu hình thực tế, ví dụ:

```bash
DB_NAME=flightbooking DB_USER=flight ./scripts/backup-postgres.sh
```

Chỉ sử dụng ví dụ trên nếu `DB_NAME` và `DB_USER` đúng với PostgreSQL đang chạy trên VPS.

## 3. Cấu hình Cron chạy mỗi 5 phút 1 lần

Mở crontab của tài khoản đang chạy Docker. Nếu bạn đăng nhập bằng `root`, chạy:

```bash
crontab -e
```

Thêm nội dung (hoặc sửa dòng cron cũ nếu đã tạo trước đó):

```cron
CRON_TZ=Asia/Ho_Chi_Minh
*/5 * * * * cd /root/Datve && /root/Datve/scripts/backup-postgres.sh >> /var/log/vinafly-pg-backup.log 2>&1
```

Ý nghĩa:

- `CRON_TZ=Asia/Ho_Chi_Minh`: sử dụng múi giờ Việt Nam.
- `*/5 * * * *`: chạy định kỳ mỗi 5 phút 1 lần (phút 00, 05, 10, 15, ...).
- `cd /root/Datve`: chuyển vào thư mục chứa Docker Compose trước khi chạy script.
- `>> ... 2>&1`: ghi cả đầu ra thông thường và lỗi vào file log.

Lưu crontab rồi kiểm tra:

```bash
crontab -l
```

## 4. Kiểm tra kết quả chạy

Có thể chạy script thủ công một lần để kiểm tra ngay, không cần chờ đến mốc 5 phút:

```bash
cd /root/Datve
/root/Datve/scripts/backup-postgres.sh
```

Kiểm tra file backup:

```bash
ls -lh /root/Datve/backups/postgres/
```

Xem log Cron:

```bash
tail -n 50 /var/log/vinafly-pg-backup.log
```

Nếu chưa có log, có thể Cron chưa chạy lần nào hoặc script chưa ghi nội dung ra log. Kiểm tra trạng thái dịch vụ Cron bằng:

```bash
systemctl status cron
```

## 5. Chính sách giữ backup (tối đa 10 bản mới nhất)

Script `backup-postgres.sh` tự động giữ tối đa `MAX_BACKUPS` bản mới nhất (mặc định `10` bản, tương đương ~50 phút gần nhất khi chạy 5 phút/lần), tự xóa các bản cũ hơn ngay sau mỗi lần backup thành công và dùng `flock` để tránh 2 lần chạy chồng chéo nhau.

Nếu muốn thay đổi số lượng bản cần giữ (ví dụ giữ `20` bản), có thể truyền `MAX_BACKUPS` trực tiếp trong crontab:

```cron
CRON_TZ=Asia/Ho_Chi_Minh
*/5 * * * * cd /root/Datve && MAX_BACKUPS=20 /root/Datve/scripts/backup-postgres.sh >> /var/log/vinafly-pg-backup.log 2>&1
```

## 6. Khôi phục dữ liệu từ file backup

Ví dụ khôi phục một file backup:

```bash
cd /root/Datve
gunzip -c backups/postgres/flightbooking_YYYYMMDD_HHMMSS.sql.gz \
  | docker compose exec -T postgres psql -U flight -d flightbooking
```

Thay tên file, user và database bằng giá trị thực tế. Lệnh khôi phục có thể ghi đè hoặc gây xung đột với dữ liệu hiện tại; hãy xác nhận đúng môi trường và có bản backup an toàn trước khi thực hiện.
