package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.SeatHold;
import com.example.domesticflightbookingwebbackend.entity.SeatHoldStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface SeatHoldRepository extends JpaRepository<SeatHold, Long> {

    @EntityGraph(attributePaths = {
            "passenger",
            "flightSeat", "flightSeat.flight",
            "flightSeat.aircraftSeat", "flightSeat.aircraftSeat.seatType"
    })
    List<SeatHold> findByBookingIdOrderByIdAsc(Long bookingId);

    @EntityGraph(attributePaths = {"passenger", "flightSeat", "flightSeat.flight"})
    List<SeatHold> findByBookingIdAndStatusIn(Long bookingId, Collection<SeatHoldStatus> statuses);

    @EntityGraph(attributePaths = {"passenger", "flightSeat"})
    List<SeatHold> findByBookingIdInAndStatusIn(Collection<Long> bookingIds, Collection<SeatHoldStatus> statuses);

    /** Tìm các lượt giữ ghế đang ở trạng thái HOLD nhưng đã hết hạn 15 phút để job giải phóng. */
    @EntityGraph(attributePaths = {"booking", "flightSeat"})
    List<SeatHold> findByStatusAndHoldExpiresAtBefore(SeatHoldStatus status, LocalDateTime now);

    /** Lượt giữ ghế đã hết hạn của một ghế cụ thể — nhả ngay trước khi người khác giữ ghế đó. */
    @EntityGraph(attributePaths = {"booking", "flightSeat"})
    java.util.Optional<SeatHold> findFirstByFlightSeatIdAndStatusAndHoldExpiresAtBefore(
            Long flightSeatId, SeatHoldStatus status, LocalDateTime now);

    /** Lượt giữ ghế đã hết hạn của riêng một chuyến bay — dùng để nhả ghế ngay khi đọc sơ đồ ghế. */
    @EntityGraph(attributePaths = {"booking", "flightSeat"})
    @org.springframework.data.jpa.repository.Query("""
            SELECT sh FROM SeatHold sh
            WHERE sh.flightSeat.flight.id = :flightId
              AND sh.status = :status
              AND sh.holdExpiresAt < :now
            """)
    List<SeatHold> findExpiredHoldsForFlight(
            @org.springframework.data.repository.query.Param("flightId") Long flightId,
            @org.springframework.data.repository.query.Param("status") SeatHoldStatus status,
            @org.springframework.data.repository.query.Param("now") LocalDateTime now);

    /** Toàn bộ lượt giữ/xác nhận ghế của một chuyến bay — dùng đối soát đồng bộ với tồn ghế. */
    @EntityGraph(attributePaths = {"booking", "flightSeat"})
    @org.springframework.data.jpa.repository.Query("""
            SELECT sh FROM SeatHold sh
            WHERE sh.flightSeat.flight.id = :flightId
              AND sh.status IN :statuses
            """)
    List<SeatHold> findByFlightIdAndStatusIn(
            @org.springframework.data.repository.query.Param("flightId") Long flightId,
            @org.springframework.data.repository.query.Param("statuses") Collection<SeatHoldStatus> statuses);
}
