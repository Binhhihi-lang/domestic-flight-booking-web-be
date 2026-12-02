package com.example.domesticflightbookingwebbackend.dto.request.flight;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Payload POST/PUT /api/admin/flights (Phase 2).
 */
public record FlightRequest(

        /**
         * Số hiệu chuyến bay. Bỏ trống khi TẠO MỚI để hệ thống tự sinh theo quy ước
         * {@code <mã hãng><số thứ tự trong năm>_<yyyyMMdd>} (ví dụ {@code 9G401_20260701});
         * khi CẬP NHẬT mà bỏ trống thì giữ nguyên số hiệu hiện tại.
         */
        @Size(max = 20, message = "Số hiệu chuyến bay tối đa 20 ký tự")
        @Pattern(regexp = "^$|^[A-Za-z0-9_-]+$",
                message = "Số hiệu chuyến bay chỉ gồm chữ, số, dấu gạch ngang và gạch dưới")
        String flightNumber,

        @NotNull(message = "Hãng hàng không không được để trống")
        Long airlineId,

        @NotNull(message = "Máy bay không được để trống")
        Long aircraftId,

        @NotNull(message = "Sân bay đi không được để trống")
        Long departureAirportId,

        @NotNull(message = "Sân bay đến không được để trống")
        Long arrivalAirportId,

        @NotNull(message = "Giờ khởi hành dự kiến không được để trống")
        LocalDateTime scheduledDeparture,

        @NotNull(message = "Giờ đến dự kiến không được để trống")
        LocalDateTime scheduledArrival,

        /** Trạng thái vận hành: DRAFT | SCHEDULED | BOARDING | DELAYED | DEPARTED | ARRIVED | CANCELLED. */
        @Pattern(
                regexp = "(?i)DRAFT|SCHEDULED|BOARDING|DELAYED|DEPARTED|ARRIVED|CANCELLED",
                message = "Trạng thái vận hành không hợp lệ")
        String operationStatus,

        /** Trạng thái mở bán: OPEN | CLOSED. */
        @Pattern(regexp = "(?i)OPEN|CLOSED", message = "Trạng thái bán chỉ nhận OPEN hoặc CLOSED")
        String salesStatus,

        /** Chuyến bay gốc nếu đây là chuyến bay bổ sung khi cầu cao (null = chuyến thường). */
        Long parentFlightId,

        /** Lý do thay đổi trạng thái vận hành (bắt buộc khi DELAYED hoặc CANCELLED). */
        @Size(max = 500, message = "Lý do thay đổi trạng thái tối đa 500 ký tự")
        String statusReason
) {
}
