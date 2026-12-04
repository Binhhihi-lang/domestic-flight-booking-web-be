package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.Flight;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FlightRepository extends JpaRepository<Flight, Long>, JpaSpecificationExecutor<Flight> {

    /** Không cho trùng số hiệu + giờ khởi hành trên các bản ghi chưa xóa mềm (V5). */
    boolean existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(
            String flightNumber, LocalDateTime scheduledDeparture);

    boolean existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(
            String flightNumber, LocalDateTime scheduledDeparture, Long id);

    /** Số hiệu của các chuyến cùng hãng, cùng tuyến và cùng giờ cất cánh (để tái dùng định danh). */
    @Query("""
            SELECT f.flightNumber FROM Flight f
            WHERE f.isDeleted = false
              AND f.airline.id = :airlineId
              AND f.departureAirport.id = :departureAirportId
              AND f.arrivalAirport.id = :arrivalAirportId
              AND EXTRACT(HOUR FROM f.scheduledDeparture) = :hour
              AND EXTRACT(MINUTE FROM f.scheduledDeparture) = :minute
            ORDER BY f.scheduledDeparture ASC
            """)
    List<String> findFlightNumbersForSchedule(
            @Param("airlineId") Long airlineId,
            @Param("departureAirportId") Long departureAirportId,
            @Param("arrivalAirportId") Long arrivalAirportId,
            @Param("hour") int hour,
            @Param("minute") int minute);

    /** Toàn bộ số hiệu hiện có của một hãng — dùng cấp số thứ tự mới. */
    @Query("""
            SELECT f.flightNumber FROM Flight f
            WHERE f.isDeleted = false
              AND f.airline.id = :airlineId
            """)
    List<String> findAllFlightNumbers(@Param("airlineId") Long airlineId);

    /** Nạp kèm hãng, máy bay, sân bay đi/đến và thành phố trong 1 câu SQL chống N+1. */
    @Override
    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city",
            "parentFlight"
    })
    Page<Flight> findAll(Specification<Flight> spec, Pageable pageable);

    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city",
            "parentFlight"
    })
    Optional<Flight> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city",
            "parentFlight"
    })
    List<Flight> findWithDetailsByIdIn(java.util.Collection<Long> ids);

    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city",
            "parentFlight"
    })
    List<Flight> findByParentFlightIdAndIsDeletedFalseOrderByScheduledDepartureAsc(Long parentFlightId);

    /**
     * Tìm ID các chuyến bay theo bộ lọc quản trị kèm phân tích tồn ghế và xếp hạng ghế trống/lấp đầy.
     * Truyền giá trị mặc định không null (-1L, "", false) để tránh lỗi ép kiểu JDBC trên PostgreSQL.
     */
    @Query(
            value = """
                SELECT f.id
                FROM flights f
                JOIN airlines al ON al.id = f.airline_id
                JOIN aircrafts ac ON ac.id = f.aircraft_id
                JOIN airports dep ON dep.id = f.departure_airport_id
                JOIN airports arr ON arr.id = f.arrival_airport_id
                LEFT JOIN (
                    SELECT flight_id,
                           COUNT(*) AS total_seats,
                           COUNT(*) FILTER (WHERE status = 'AVAILABLE') AS avail_seats
                    FROM flight_seats
                    GROUP BY flight_id
                ) fs ON fs.flight_id = f.id
                WHERE f.is_deleted = false
                  AND (:airlineId = -1 OR f.airline_id = :airlineId)
                  AND (:depAirportId = -1 OR f.departure_airport_id = :depAirportId)
                  AND (:arrAirportId = -1 OR f.arrival_airport_id = :arrAirportId)
                  AND (:hasDateFilter = false OR (f.scheduled_departure >= :depStart AND f.scheduled_departure < :depEnd))
                  AND (:opStatus = '' OR f.operation_status = :opStatus)
                  AND (:salesStatus = '' OR f.sales_status = :salesStatus)
                  AND (:upcomingOnly = false OR (f.scheduled_departure >= :nowTs AND f.operation_status NOT IN ('DEPARTED', 'ARRIVED', 'CANCELLED')))
                  AND (:keyword = '' OR LOWER(f.flight_number) LIKE :keywordLike
                       OR LOWER(al.airline_code) LIKE :keywordLike
                       OR LOWER(al.airline_name) LIKE :keywordLike
                       OR LOWER(dep.airport_code) LIKE :keywordLike
                       OR LOWER(arr.airport_code) LIKE :keywordLike)
                  AND (
                      :seatFilter = ''
                      OR (:seatFilter = 'LOW_SEATS' AND fs.total_seats IS NOT NULL AND fs.avail_seats > 0
                          AND (fs.avail_seats <= 20 OR fs.avail_seats * 100 <= fs.total_seats * 20))
                      OR (:seatFilter = 'SOLD_OUT' AND fs.total_seats IS NOT NULL AND fs.avail_seats = 0)
                      OR (:seatFilter = 'AVAILABLE' AND COALESCE(fs.avail_seats, ac.seat_capacity) > 20
                          AND COALESCE(fs.avail_seats, ac.seat_capacity) * 100 > COALESCE(NULLIF(fs.total_seats, 0), ac.seat_capacity) * 20)
                  )
                ORDER BY
                  CASE WHEN :sortMode = 'AVAIL_ASC' THEN COALESCE(fs.avail_seats, ac.seat_capacity) END ASC,
                  CASE WHEN :sortMode = 'AVAIL_DESC' THEN COALESCE(fs.avail_seats, ac.seat_capacity) END DESC,
                  CASE WHEN :sortMode = 'OCCUPANCY_DESC' THEN
                    (COALESCE(NULLIF(fs.total_seats, 0), ac.seat_capacity) - COALESCE(fs.avail_seats, ac.seat_capacity)) * 1.0
                    / GREATEST(COALESCE(NULLIF(fs.total_seats, 0), ac.seat_capacity), 1)
                  END DESC,
                  CASE WHEN :sortMode = 'DEP_DESC' THEN f.scheduled_departure END DESC,
                  f.scheduled_departure ASC,
                  f.id ASC
                """,
            countQuery = """
                SELECT COUNT(*)
                FROM flights f
                JOIN airlines al ON al.id = f.airline_id
                JOIN aircrafts ac ON ac.id = f.aircraft_id
                JOIN airports dep ON dep.id = f.departure_airport_id
                JOIN airports arr ON arr.id = f.arrival_airport_id
                LEFT JOIN (
                    SELECT flight_id,
                           COUNT(*) AS total_seats,
                           COUNT(*) FILTER (WHERE status = 'AVAILABLE') AS avail_seats
                    FROM flight_seats
                    GROUP BY flight_id
                ) fs ON fs.flight_id = f.id
                WHERE f.is_deleted = false
                  AND (:airlineId = -1 OR f.airline_id = :airlineId)
                  AND (:depAirportId = -1 OR f.departure_airport_id = :depAirportId)
                  AND (:arrAirportId = -1 OR f.arrival_airport_id = :arrAirportId)
                  AND (:hasDateFilter = false OR (f.scheduled_departure >= :depStart AND f.scheduled_departure < :depEnd))
                  AND (:opStatus = '' OR f.operation_status = :opStatus)
                  AND (:salesStatus = '' OR f.sales_status = :salesStatus)
                  AND (:upcomingOnly = false OR (f.scheduled_departure >= :nowTs AND f.operation_status NOT IN ('DEPARTED', 'ARRIVED', 'CANCELLED')))
                  AND (:keyword = '' OR LOWER(f.flight_number) LIKE :keywordLike
                       OR LOWER(al.airline_code) LIKE :keywordLike
                       OR LOWER(al.airline_name) LIKE :keywordLike
                       OR LOWER(dep.airport_code) LIKE :keywordLike
                       OR LOWER(arr.airport_code) LIKE :keywordLike)
                  AND (
                      :seatFilter = ''
                      OR (:seatFilter = 'LOW_SEATS' AND fs.total_seats IS NOT NULL AND fs.avail_seats > 0
                          AND (fs.avail_seats <= 20 OR fs.avail_seats * 100 <= fs.total_seats * 20))
                      OR (:seatFilter = 'SOLD_OUT' AND fs.total_seats IS NOT NULL AND fs.avail_seats = 0)
                      OR (:seatFilter = 'AVAILABLE' AND COALESCE(fs.avail_seats, ac.seat_capacity) > 20
                          AND COALESCE(fs.avail_seats, ac.seat_capacity) * 100 > COALESCE(NULLIF(fs.total_seats, 0), ac.seat_capacity) * 20)
                  )
                """,
            nativeQuery = true)
    Page<Long> findFlightIdsWithSeatMetrics(
            @Param("airlineId") long airlineId,
            @Param("depAirportId") long depAirportId,
            @Param("arrAirportId") long arrAirportId,
            @Param("hasDateFilter") boolean hasDateFilter,
            @Param("depStart") LocalDateTime depStart,
            @Param("depEnd") LocalDateTime depEnd,
            @Param("opStatus") String opStatus,
            @Param("salesStatus") String salesStatus,
            @Param("upcomingOnly") boolean upcomingOnly,
            @Param("nowTs") LocalDateTime nowTs,
            @Param("keyword") String keyword,
            @Param("keywordLike") String keywordLike,
            @Param("seatFilter") String seatFilter,
            @Param("sortMode") String sortMode,
            Pageable pageable);

    /**
     * Tìm các chuyến bay đang MỞ BÁN (OPEN), chưa hủy, chưa xóa mềm theo tuyến và khoảng giờ khởi hành trong ngày.
     * Sắp xếp theo giờ khởi hành tăng dần; dùng index {@code idx_flights_route_departure}.
     */
    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city"
    })
    @Query("""
            SELECT f FROM Flight f
            WHERE f.isDeleted = false
              AND f.salesStatus = com.example.domesticflightbookingwebbackend.entity.SalesStatus.OPEN
              AND f.operationStatus <> com.example.domesticflightbookingwebbackend.entity.FlightOperationStatus.CANCELLED
              AND f.departureAirport.id = :departureAirportId
              AND f.arrivalAirport.id = :arrivalAirportId
              AND f.scheduledDeparture >= :startOfDay
              AND f.scheduledDeparture < :endOfDay
            ORDER BY f.scheduledDeparture ASC
            """)
    List<Flight> findOpenFlightsForSearch(
            @Param("departureAirportId") Long departureAirportId,
            @Param("arrivalAirportId") Long arrivalAirportId,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay);

    /** Lấy danh sách chuyến bay trong khoảng thời gian (dùng cho Dashboard vận hành của Staff). */
    @EntityGraph(attributePaths = {
            "airline", "aircraft",
            "departureAirport", "departureAirport.city",
            "arrivalAirport", "arrivalAirport.city"
    })
    @Query("""
            SELECT f FROM Flight f
            WHERE f.isDeleted = false
              AND f.scheduledDeparture >= :from
              AND f.scheduledDeparture < :to
            ORDER BY f.scheduledDeparture ASC
            """)
    List<Flight> findFlightsInWindow(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
