# Domestic Flight Booking Web — Backend (VinaFly)

[![CI - Backend Build & Test](https://github.com/Binhhihi-lang/domestic-flight-booking-web-be/actions/workflows/ci.yml/badge.svg)](https://github.com/Binhhihi-lang/domestic-flight-booking-web-be/actions/workflows/ci.yml)
[![Deploy Backend to Docker Hub & VPS](https://github.com/Binhhihi-lang/domestic-flight-booking-web-be/actions/workflows/deploy.yml/badge.svg)](https://github.com/Binhhihi-lang/domestic-flight-booking-web-be/actions/workflows/deploy.yml)

REST API & WebSocket backend cho hệ thống đặt vé máy bay nội địa **VinaFly**, xây dựng bằng **Java 17**, **Spring Boot 4.1.1**, **PostgreSQL 18** (Flyway) và **Redis 7.2**.

## Chạy nhanh bằng Docker Compose

```powershell
docker compose up -d --build
```

Xem chi tiết kiến trúc container và chế độ chạy tại [docs/Docker_Hoa_Trien_Khai.md](docs/Docker_Hoa_Trien_Khai.md).

## Phát triển & Kiểm thử cục bộ

```powershell
# Khởi động hạ tầng PostgreSQL + Redis
docker compose up -d postgres redis

# Biên dịch và chạy toàn bộ Unit Test
./mvnw -s D:\Maven\.m2\settings.xml test

# Chạy ứng dụng với profile local
./mvnw -s D:\Maven\.m2\settings.xml spring-boot:run "-Dspring-boot.run.profiles=local"
```

## Tài liệu kỹ thuật

- [Kiến trúc tổng thể hệ thống](docs/Kien_truc_Tong_the_He_Thong.md)
- [Thiết kế cơ sở dữ liệu](docs/Database_Design_Domestic_Flight_Booking_v0.5.md)
- [Đặc tả API](docs/API_Design_Website_Dat_Ve_May_Bay_v0.4.md)
- [Hướng dẫn Docker hóa & Triển khai](docs/Docker_Hoa_Trien_Khai.md)
