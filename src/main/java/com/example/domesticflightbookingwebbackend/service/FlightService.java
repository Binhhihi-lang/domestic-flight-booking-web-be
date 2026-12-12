package com.example.domesticflightbookingwebbackend.service;

import com.example.domesticflightbookingwebbackend.common.ListQuery;
import com.example.domesticflightbookingwebbackend.common.PageData;
import com.example.domesticflightbookingwebbackend.common.PageMapper;
import com.example.domesticflightbookingwebbackend.dto.request.flight.FlightRequest;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightDetailResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.FlightSearchResult;
import com.example.domesticflightbookingwebbackend.dto.response.flight.PopularRouteResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.PricedFareResponse;
import com.example.domesticflightbookingwebbackend.dto.response.flight.RouteDurationResponse;
import java.time.Duration;
import com.example.domesticflightbookingwebbackend.entity.Aircraft;
import com.example.domesticflightbookingwebbackend.entity.Airline;
import com.example.domesticflightbookingwebbackend.entity.Airport;
import com.example.domesticflightbookingwebbackend.entity.Flight;
import com.example.domesticflightbookingwebbackend.entity.FlightOperationStatus;
import com.example.domesticflightbookingwebbackend.entity.FlightSeatStatus;
import com.example.domesticflightbookingwebbackend.entity.SalesStatus;
import com.example.domesticflightbookingwebbackend.entity.TripType;
import com.example.domesticflightbookingwebbackend.exception.AppException;
import com.example.domesticflightbookingwebbackend.exception.BusinessException;
import com.example.domesticflightbookingwebbackend.exception.DuplicateResourceException;
import com.example.domesticflightbookingwebbackend.exception.ErrorCode;
import com.example.domesticflightbookingwebbackend.exception.ResourceNotFoundException;
import com.example.domesticflightbookingwebbackend.mapper.FlightMapper;
import com.example.domesticflightbookingwebbackend.repository.AircraftRepository;
import com.example.domesticflightbookingwebbackend.repository.AircraftSeatRepository;
import com.example.domesticflightbookingwebbackend.repository.AirlineRepository;
import com.example.domesticflightbookingwebbackend.repository.AirportRepository;
import com.example.domesticflightbookingwebbackend.repository.BookingSegmentRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightFareRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightRepository;
import com.example.domesticflightbookingwebbackend.repository.FlightSeatRepository;
import com.example.domesticflightbookingwebbackend.repository.PassengerRepository;
import com.example.domesticflightbookingwebbackend.repository.SeatHoldRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Nghiệp vụ Chuyến bay — Quản trị & Tìm kiếm công khai (Phase 2 — B2.1).
 *
 * <p>Quy tắc nghiệp vụ (DB v0.5 mục 3.3 C.1, mục 5.1, API v0.4 mục 3):
 * <ul>
 *   <li>Chuyến bay mới mặc định {@code operation_status = DRAFT}, {@code sales_status = CLOSED}.</li>
 *   <li>{@code departure_airport_id <> arrival_airport_id} và {@code scheduled_arrival > scheduled_departure}.</li>
 *   <li>UNIQUE {@code (flight_number, scheduled_departure)} trên các bản ghi chưa xóa mềm.</li>
 *   <li>Chỉ chọn được máy bay đang ACTIVE và đã có sơ đồ ghế đủ {@code seat_capacity}.</li>
 *   <li>Không cho đổi máy bay ({@code aircraft_id}) hoặc xóa chuyến bay khi đã phát sinh Booking.</li>
 *   <li>Mở bán ({@code activate}): chuyến bay chưa hủy/cất cánh, bắt buộc đã có ít nhất 1 dòng giá
 *       ({@code flight_fares}); tự động sinh tồn ghế ({@code flight_seats}) nếu chưa sinh, chuyển
 *       {@code sales_status = OPEN} và nếu đang {@code DRAFT} thì chuyển sang {@code SCHEDULED}.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlightService {

    private static final String[] SORT_WHITELIST = {
            "flight_number", "scheduled_departure", "scheduled_arrival", "created_at"
    };
    private static final DateTimeFormatter FLIGHT_NUMBER_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final FlightRepository flightRepository;
    private final AirlineRepository airlineRepository;
    private final AircraftRepository aircraftRepository;
    private final AirportRepository airportRepository;
    private final AircraftSeatRepository aircraftSeatRepository;
    private final FlightFareRepository flightFareRepository;
    private final FlightSeatRepository flightSeatRepository;
    private final BookingSegmentRepository bookingSegmentRepository;
    private final FlightFareService flightFareService;
    private final SeatInventoryService seatInventoryService;
    private final FlightMapper flightMapper;
    private final RouteDurationEstimator routeDurationEstimator;
    private NotificationService notificationService;
    private PassengerRepository passengerRepository;
    private SeatHoldRepository seatHoldRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setNotificationService(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setPassengerRepository(PassengerRepository passengerRepository) {
        this.passengerRepository = passengerRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setSeatHoldRepository(SeatHoldRepository seatHoldRepository) {
        this.seatHoldRepository = seatHoldRepository;
    }

    /**
     * Tìm kiếm chuyến bay công khai cho khách ({@code GET /api/public/flights/search}).
     * Chỉ trả các chuyến đang {@code OPEN}, chưa hủy, chưa xóa mềm, có ít nhất 1 hạng vé đang hiệu lực
     * và còn đủ số ghế trống cho số hành khách cần ghế ({@code passengers}).
     */
    @Transactional(readOnly = true)
    public List<FlightSearchResult> search(
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDate departureDate,
            int passengers,
            TripType tripType) {
        if (departureAirportId == null || arrivalAirportId == null || departureDate == null) {
            throw new AppException(ErrorCode.VALIDATION_ERROR,
                    "Phải cung cấp sân bay đi, sân bay đến và ngày khởi hành");
        }
        if (departureAirportId.equals(arrivalAirportId)) {
            throw new BusinessException("Sân bay đi và sân bay đến không được trùng nhau");
        }
        if (passengers < 1 || passengers > 9) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Số hành khách phải từ 1 đến 9");
        }
        if (tripType == null) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "Loại hành trình (trip_type) là bắt buộc");
        }
        LocalDate today = LocalDate.now();
        if (departureDate.isBefore(today)) {
            throw new AppException(ErrorCode.VALIDATION_ERROR,
                    "Ngày khởi hành không được ở trong quá khứ (chỉ tìm từ ngày hiện tại trở đi)");
        }

        LocalDateTime startOfDay = departureDate.equals(today)
                ? LocalDateTime.now()
                : departureDate.atStartOfDay();
        LocalDateTime endOfDay = departureDate.plusDays(1).atStartOfDay();

        List<Flight> flights = flightRepository.findOpenFlightsForSearch(
                departureAirportId, arrivalAirportId, startOfDay, endOfDay);
        if (flights.isEmpty()) {
            return List.of();
        }

        List<Long> flightIds = flights.stream().map(Flight::getId).toList();
        Map<Long, List<PricedFareResponse>> faresByFlight = flightFareService.getPricedFaresByFlightIds(flightIds);

        List<FlightSearchResult> results = new ArrayList<>();
        for (Flight flight : flights) {
            List<PricedFareResponse> allFares = faresByFlight.getOrDefault(flight.getId(), List.of());
            List<PricedFareResponse> availableFares = allFares.stream()
                    .filter(f -> f.seatsAvailable() >= passengers)
                    .toList();
            if (!availableFares.isEmpty()) {
                results.add(flightMapper.toSearchResult(flight, availableFares));
            }
        }
        return results;
    }

    /**
     * Tổng hợp tuyến bay phổ biến cho trang chủ ({@code GET /api/public/flights/popular-routes}).
     * Chỉ tính các chuyến {@code OPEN}, chưa hủy, khởi hành trong {@code days} ngày tới và có dòng
     * giá còn hiệu lực; giá trả về là {@code base_fare + tax_fee} thấp nhất của tuyến.
     *
     * @param limit số tuyến trả về (1–20)
     * @param days  khoảng ngày nhìn trước (1–90)
     */
    @Transactional(readOnly = true)
    public List<PopularRouteResponse> getPopularRoutes(int limit, int days) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        int safeDays = Math.min(Math.max(days, 1), 90);
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> rows = flightRepository.findPopularRoutes(
                now, now.plusDays(safeDays), now.minusDays(30), safeLimit);
        return rows.stream()
                .map(row -> new PopularRouteResponse(
                        (String) row[0],
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        (String) row[4],
                        (BigDecimal) row[5],
                        ((Number) row[6]).longValue(),
                        ((Number) row[7]).longValue(),
                        row[8] == null ? null : ((Number) row[8]).intValue()))
                .toList();
    }

    /** Danh sách chuyến bay công khai cho khách (chỉ chuyến OPEN và chưa hủy). */
    @Transactional(readOnly = true)
    public PageData<FlightResponse> listPublic(
            ListQuery query,
            Long airlineId,
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDate departureDate) {
        Pageable pageable = PageMapper.toPageable(query, "scheduledDeparture", SORT_WHITELIST);
        Specification<Flight> spec = buildSpec(
                query, airlineId, departureAirportId, arrivalAirportId, departureDate,
                null, SalesStatus.OPEN.name(), true);
        Page<Flight> page = flightRepository.findAll(spec, pageable);
        return toPageDataWithSeatSummary(page);
    }

    /** Chi tiết chuyến bay công khai cho khách (chỉ chuyến OPEN và chưa hủy — không lộ danh sách hành khách). */
    @Transactional
    public FlightDetailResponse getPublicById(Long id) {
        Flight flight = findOrThrow(id);
        if (flight.getSalesStatus() != SalesStatus.OPEN
                || flight.getOperationStatus() == FlightOperationStatus.CANCELLED) {
            throw new ResourceNotFoundException("Chuyến bay không tồn tại");
        }
        seatInventoryService.reconcileSeatStatuses(id);
        return buildDetailResponse(flight, false);
    }

    /** Danh sách chuyến bay cho màn quản trị (ADMIN/STAFF). */
    @Transactional(readOnly = true)
    public PageData<FlightResponse> list(
            ListQuery query,
            Long airlineId,
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDate departureDate,
            String operationStatus,
            String salesStatus) {
        return list(query, airlineId, departureAirportId, arrivalAirportId,
                departureDate, operationStatus, salesStatus, null);
    }

    /** Danh sách chuyến bay cho màn quản trị (ADMIN/STAFF), hỗ trợ lọc & xếp hạng ghế trống. */
    @Transactional(readOnly = true)
    public PageData<FlightResponse> list(
            ListQuery query,
            Long airlineId,
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDate departureDate,
            String operationStatus,
            String salesStatus,
            String seatFilter) {
        String normSeatFilter = normalizeSeatFilter(seatFilter);
        String sortMode = resolveSeatSortMode(query.getSort());
        boolean useSeatMetricsQuery = !normSeatFilter.isEmpty() || sortMode != null;

        if (!useSeatMetricsQuery) {
            Pageable pageable = PageMapper.toPageable(query, "scheduledDeparture", SORT_WHITELIST);
            Specification<Flight> spec = buildSpec(
                    query, airlineId, departureAirportId, arrivalAirportId, departureDate,
                    operationStatus, salesStatus, false);
            Page<Flight> page = flightRepository.findAll(spec, pageable);
            return toPageDataWithSeatSummary(page);
        }

        String effectiveSortMode = sortMode != null ? sortMode : "DEP_ASC";
        boolean upcomingOnly = departureDate == null && (
                "LOW_SEATS".equals(normSeatFilter)
                        || "SOLD_OUT".equals(normSeatFilter)
                        || "AVAIL_ASC".equals(effectiveSortMode)
                        || "OCCUPANCY_DESC".equals(effectiveSortMode));

        LocalDateTime nowTs = LocalDateTime.now();
        LocalDateTime depStart = departureDate != null
                ? departureDate.atStartOfDay()
                : LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime depEnd = departureDate != null
                ? departureDate.plusDays(1).atStartOfDay()
                : LocalDateTime.of(2000, 1, 2, 0, 0);
        String op = operationStatus == null ? "" : operationStatus.trim().toUpperCase();
        String sales = salesStatus == null ? "" : salesStatus.trim().toUpperCase();
        String kw = query.getKeywordOrNull();
        String keyword = kw == null ? "" : kw.toLowerCase();
        String keywordLike = "%" + keyword + "%";

        org.springframework.data.domain.PageRequest pageReq = org.springframework.data.domain.PageRequest.of(
                query.getPageOrDefault() - 1, query.getSizeOrDefault());
        Page<Long> idPage = flightRepository.findFlightIdsWithSeatMetrics(
                airlineId == null ? -1L : airlineId,
                departureAirportId == null ? -1L : departureAirportId,
                arrivalAirportId == null ? -1L : arrivalAirportId,
                departureDate != null,
                depStart,
                depEnd,
                op,
                sales,
                upcomingOnly,
                nowTs,
                keyword,
                keywordLike,
                normSeatFilter,
                effectiveSortMode,
                pageReq);

        List<Long> orderedIds = idPage.getContent();
        if (orderedIds.isEmpty()) {
            return new PageData<>(List.of(), new PageData.Pagination(
                    idPage.getNumber() + 1, idPage.getSize(), idPage.getTotalElements(), idPage.getTotalPages()));
        }

        Map<Long, Flight> byId = new java.util.HashMap<>();
        for (Flight f : flightRepository.findWithDetailsByIdIn(orderedIds)) {
            byId.put(f.getId(), f);
        }
        List<Flight> orderedFlights = orderedIds.stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .toList();

        List<FlightResponse> items = mapFlightsWithSeatSummary(orderedFlights);
        return new PageData<>(items, new PageData.Pagination(
                idPage.getNumber() + 1, idPage.getSize(), idPage.getTotalElements(), idPage.getTotalPages()));
    }

    /**
     * Nạp tổng ghế & ghế còn trống cho toàn bộ trang kết quả bằng ĐÚNG 1 câu query GROUP BY
     * trên {@link FlightSeatRepository} (chống N+1); chuyến chưa sinh tồn ghế fallback theo sức chứa máy bay.
     */
    private PageData<FlightResponse> toPageDataWithSeatSummary(Page<Flight> page) {
        List<Flight> content = page.getContent();
        if (content.isEmpty()) {
            return PageMapper.toPageData(page, flightMapper::toResponse);
        }
        Map<Long, FlightSeatRepository.FlightSeatSummary> summaryByFlightId = loadSeatSummaryMap(content);
        return PageMapper.toPageData(page, flight -> toResponseWithSummary(flight, summaryByFlightId));
    }

    private List<FlightResponse> mapFlightsWithSeatSummary(List<Flight> flights) {
        if (flights.isEmpty()) {
            return List.of();
        }
        Map<Long, FlightSeatRepository.FlightSeatSummary> summaryByFlightId = loadSeatSummaryMap(flights);
        return flights.stream()
                .map(f -> toResponseWithSummary(f, summaryByFlightId))
                .toList();
    }

    private Map<Long, FlightSeatRepository.FlightSeatSummary> loadSeatSummaryMap(List<Flight> flights) {
        List<Long> flightIds = flights.stream().map(Flight::getId).toList();
        Map<Long, FlightSeatRepository.FlightSeatSummary> summaryByFlightId = new java.util.HashMap<>();
        List<FlightSeatRepository.FlightSeatSummary> rows = flightSeatRepository.summarizeSeatsByFlightIds(flightIds);
        if (rows != null) {
            for (FlightSeatRepository.FlightSeatSummary row : rows) {
                summaryByFlightId.put(row.getFlightId(), row);
            }
        }
        return summaryByFlightId;
    }

    private FlightResponse toResponseWithSummary(
            Flight flight,
            Map<Long, FlightSeatRepository.FlightSeatSummary> summaryByFlightId) {
        FlightSeatRepository.FlightSeatSummary summary = summaryByFlightId.get(flight.getId());
        Integer fallbackCap = flight.getAircraft() != null ? flight.getAircraft().getSeatCapacity() : 0;
        if (summary != null && summary.getTotalSeats() != null && summary.getTotalSeats() > 0) {
            int cap = summary.getTotalSeats().intValue();
            int avail = summary.getAvailableSeats() == null ? 0 : summary.getAvailableSeats().intValue();
            return flightMapper.toResponse(flight, cap, avail);
        }
        return flightMapper.toResponse(flight, fallbackCap, fallbackCap);
    }

    /** Chi tiết chuyến bay cho màn quản trị (ADMIN/STAFF — kèm danh sách hành khách). */
    @Transactional
    public FlightDetailResponse getById(Long id) {
        Flight flight = findOrThrow(id);
        seatInventoryService.reconcileSeatStatuses(id);
        return buildDetailResponse(flight, true);
    }

    /** Thời gian bay dự kiến của một chặng — phục vụ cảnh báo trên form tạo/sửa chuyến. */
    @Transactional(readOnly = true)
    public RouteDurationResponse getRouteDuration(Long departureAirportId, Long arrivalAirportId) {
        Airport dep = airportRepository.findById(departureAirportId)
                .orElseThrow(() -> new ResourceNotFoundException("Sân bay đi không tồn tại"));
        Airport arr = airportRepository.findById(arrivalAirportId)
                .orElseThrow(() -> new ResourceNotFoundException("Sân bay đến không tồn tại"));
        return routeDurationEstimator.estimateMinutes(dep, arr)
                .map(expected -> new RouteDurationResponse(
                        expected, routeDurationEstimator.warnMinutes(expected), FlightPolicy.MAX_FLIGHT_MINUTES))
                .orElseGet(() -> new RouteDurationResponse(null, null, FlightPolicy.MAX_FLIGHT_MINUTES));
    }

    @Transactional
    public FlightResponse create(FlightRequest request) {
        validateRouteAndSchedule(request);
        validateScheduleWindow(request.scheduledDeparture(), request.scheduledArrival());
        if (request.operationStatus() != null && !request.operationStatus().isBlank()
                && !"DRAFT".equalsIgnoreCase(request.operationStatus().trim())) {
            throw new BusinessException("Chuyến bay mới khởi tạo bắt buộc ở trạng thái Nháp (DRAFT)");
        }
        Flight parentFlight = resolveParentFlight(
                request.parentFlightId(),
                null,
                request.airlineId(),
                request.departureAirportId(),
                request.arrivalAirportId(),
                request.scheduledDeparture(),
                true);

        // Nhập tay thì kiểm tra trùng trước; bỏ trống mới cần hãng để sinh số hiệu tự động.
        Airline airline = null;
        String flightNumber;
        if (request.flightNumber() != null && !request.flightNumber().isBlank()) {
            flightNumber = request.flightNumber().trim().toUpperCase();
            if (parentFlight != null
                    && baseDesignator(flightNumber).equalsIgnoreCase(baseDesignator(parentFlight.getFlightNumber()))) {
                throw new BusinessException("Chuyến bay bổ sung phải có số hiệu khác với chuyến bay gốc ("
                        + parentFlight.getFlightNumber() + ")");
            }
        } else {
            airline = resolveActiveAirlineForUpdate(request.airlineId());
            flightNumber = generateFlightNumber(airline, request, parentFlight);
        }
        if (flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(
                flightNumber, request.scheduledDeparture())) {
            throw new DuplicateResourceException("Chuyến bay " + flightNumber
                    + " khởi hành lúc " + request.scheduledDeparture() + " đã tồn tại");
        }
        if (airline == null) {
            airline = resolveActiveAirline(request.airlineId());
        }

        Aircraft aircraft = resolveReadyAircraft(request.aircraftId());
        Airport depAirport = resolveActiveAirport(request.departureAirportId(), "Sân bay đi");
        Airport arrAirport = resolveActiveAirport(request.arrivalAirportId(), "Sân bay đến");

        Flight flight = new Flight();
        flight.setFlightNumber(flightNumber);
        flight.setAirline(airline);
        flight.setAircraft(aircraft);
        flight.setDepartureAirport(depAirport);
        flight.setArrivalAirport(arrAirport);
        flight.setScheduledDeparture(request.scheduledDeparture());
        flight.setScheduledArrival(request.scheduledArrival());
        flight.setParentFlight(parentFlight);
        String normalizedReason = normalizeReason(request.statusReason());
        flight.setOperationStatus(FlightOperationStatus.DRAFT);
        flight.setStatusReason(normalizedReason);
        flight.setSalesStatus(SalesStatus.CLOSED);

        Flight saved = flightRepository.save(flight);
        log.info("Tạo chuyến bay id={} ({}) thành công", saved.getId(), saved.getFlightNumber());
        return flightMapper.toResponse(saved);
    }

    @Transactional
    public FlightResponse update(Long id, FlightRequest request) {
        Flight flight = findOrThrow(id);
        FlightOperationStatus oldOpStatus = flight.getOperationStatus();
        if (oldOpStatus == FlightOperationStatus.ARRIVED || oldOpStatus == FlightOperationStatus.CANCELLED) {
            throw new BusinessException("Chuyến bay đã ở trạng thái kết thúc ("
                    + operationStatusLabel(oldOpStatus) + ") — không thể chỉnh sửa");
        }
        if (oldOpStatus == FlightOperationStatus.DEPARTED) {
            boolean nonStatusChanged = !flight.getScheduledDeparture().equals(request.scheduledDeparture())
                    || !flight.getScheduledArrival().equals(request.scheduledArrival())
                    || !flight.getAircraft().getId().equals(request.aircraftId())
                    || !flight.getAirline().getId().equals(request.airlineId())
                    || !flight.getDepartureAirport().getId().equals(request.departureAirportId())
                    || !flight.getArrivalAirport().getId().equals(request.arrivalAirportId());
            if (nonStatusChanged) {
                throw new BusinessException("Chuyến bay đã cất cánh — chỉ được phép cập nhật trạng thái sang Đã hạ cánh");
            }
        }
        validateRouteAndSchedule(request);
        boolean scheduleOrRouteChanged = !flight.getScheduledDeparture().equals(request.scheduledDeparture())
                || !flight.getScheduledArrival().equals(request.scheduledArrival())
                || !flight.getDepartureAirport().getId().equals(request.departureAirportId())
                || !flight.getArrivalAirport().getId().equals(request.arrivalAirportId());
        if (scheduleOrRouteChanged) {
            validateScheduleWindow(request.scheduledDeparture(), request.scheduledArrival());
        }
        String requestedNumber = request.flightNumber() == null || request.flightNumber().isBlank()
                ? null
                : request.flightNumber().trim().toUpperCase();
        String flightNumber;
        if (requestedNumber == null || requestedNumber.equalsIgnoreCase(flight.getFlightNumber())) {
            boolean dateChanged = !flight.getScheduledDeparture().toLocalDate()
                    .equals(request.scheduledDeparture().toLocalDate());
            if (dateChanged) {
                flightNumber = baseDesignator(flight.getFlightNumber()) + "_"
                        + request.scheduledDeparture().toLocalDate().format(FLIGHT_NUMBER_DATE);
            } else {
                flightNumber = flight.getFlightNumber();
            }
        } else {
            flightNumber = requestedNumber;
        }
        if (flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalseAndIdNot(
                flightNumber, request.scheduledDeparture(), id)) {
            throw new DuplicateResourceException("Chuyến bay " + flightNumber
                    + " khởi hành lúc " + request.scheduledDeparture() + " đã tồn tại");
        }

        boolean aircraftChanged = !flight.getAircraft().getId().equals(request.aircraftId());
        if (aircraftChanged) {
            validateNoBooking(flight, "Không thể đổi máy bay khi chuyến bay đã có đặt chỗ");
            if (flightSeatRepository.existsByFlightId(id)) {
                throw new BusinessException("Không thể đổi máy bay khi chuyến bay đã sinh tồn ghế");
            }
            Aircraft newAircraft = resolveReadyAircraft(request.aircraftId());
            flight.setAircraft(newAircraft);
        }

        boolean scheduleChanged = !flight.getScheduledDeparture().equals(request.scheduledDeparture())
                || !flight.getScheduledArrival().equals(request.scheduledArrival());
        if (scheduleChanged) {
            if (flight.getSalesStatus() == SalesStatus.OPEN) {
                throw new BusinessException(
                        "Chuyến bay đang mở bán — không thể chỉnh sửa giờ khởi hành và giờ đến dự kiến");
            }
            validateNoBooking(flight,
                    "Không thể chỉnh sửa giờ khởi hành và giờ đến dự kiến khi chuyến bay đã có đặt chỗ");
        }

        boolean routeOrAirlineChanged = !flight.getAirline().getId().equals(request.airlineId())
                || !flight.getDepartureAirport().getId().equals(request.departureAirportId())
                || !flight.getArrivalAirport().getId().equals(request.arrivalAirportId());
        if (routeOrAirlineChanged) {
            validateNoBooking(flight, "Không thể thay đổi hãng hàng không hoặc tuyến bay khi chuyến bay đã có đặt chỗ");
        }

        Airline airline = resolveActiveAirline(request.airlineId());
        Airport depAirport = resolveActiveAirport(request.departureAirportId(), "Sân bay đi");
        Airport arrAirport = resolveActiveAirport(request.arrivalAirportId(), "Sân bay đến");
        Long existingParentId = flight.getParentFlight() != null ? flight.getParentFlight().getId() : null;
        Long effectiveParentId = existingParentId != null ? existingParentId : request.parentFlightId();
        boolean requireParentEligibility = effectiveParentId != null && !effectiveParentId.equals(existingParentId);
        Flight parentFlight = resolveParentFlight(
                effectiveParentId,
                id,
                airline.getId(),
                depAirport.getId(),
                arrAirport.getId(),
                request.scheduledDeparture(),
                requireParentEligibility);

        flight.setFlightNumber(flightNumber);
        flight.setAirline(airline);
        flight.setDepartureAirport(depAirport);
        flight.setArrivalAirport(arrAirport);
        flight.setScheduledDeparture(request.scheduledDeparture());
        flight.setScheduledArrival(request.scheduledArrival());
        flight.setParentFlight(parentFlight);

        if (request.operationStatus() != null && !request.operationStatus().isBlank()) {
            FlightOperationStatus newOpStatus =
                    FlightOperationStatus.valueOf(request.operationStatus().trim().toUpperCase());
            String normalizedReason = normalizeReason(request.statusReason());
            validateStatusReason(newOpStatus, normalizedReason);
            validateOperationStatusTransition(oldOpStatus, newOpStatus, request.scheduledDeparture());
            validateSalesOpenForStatusChange(flight, oldOpStatus, newOpStatus);
            flight.setOperationStatus(newOpStatus);
            flight.setStatusReason(normalizedReason);
            if (newOpStatus == FlightOperationStatus.CANCELLED
                    || newOpStatus == FlightOperationStatus.DEPARTED
                    || newOpStatus == FlightOperationStatus.ARRIVED) {
                flight.setSalesStatus(SalesStatus.CLOSED);
            }
        } else if (request.statusReason() != null) {
            flight.setStatusReason(normalizeReason(request.statusReason()));
        }
        flight.setUpdatedAt(LocalDateTime.now());

        Flight saved = flightRepository.save(flight);
        emitFlightChangeNotifications(saved, scheduleChanged, oldOpStatus, saved.getOperationStatus());
        log.info("Cập nhật chuyến bay id={} ({}) thành công", id, saved.getFlightNumber());
        return flightMapper.toResponse(saved);
    }

    /**
     * Mở bán chuyến bay ({@code POST /api/admin/flights/{id}/activate}).
     * Kiểm tra chuyến bay đã có bảng giá ({@code flight_fares}) và tự động sinh tồn ghế
     * ({@code flight_seats}) nếu chưa có.
     */
    @Transactional
    public FlightResponse activate(Long id) {
        Flight flight = findOrThrow(id);
        if (flight.getOperationStatus() == FlightOperationStatus.CANCELLED
                || flight.getOperationStatus() == FlightOperationStatus.DEPARTED
                || flight.getOperationStatus() == FlightOperationStatus.ARRIVED) {
            throw new BusinessException("Không thể mở bán chuyến bay ở trạng thái " + flight.getOperationStatus());
        }
        if (!flightFareRepository.existsByFlightId(id)) {
            throw new BusinessException("Chuyến bay chưa được cấu hình giá vé — không thể mở bán");
        }
        if (!flightSeatRepository.existsByFlightId(id)) {
            seatInventoryService.generateInventory(id);
        }
        FlightOperationStatus oldStatus = flight.getOperationStatus();
        if (oldStatus == FlightOperationStatus.DRAFT) {
            flight.setOperationStatus(FlightOperationStatus.SCHEDULED);
        }
        flight.setSalesStatus(SalesStatus.OPEN);
        flight.setUpdatedAt(LocalDateTime.now());

        Flight saved = flightRepository.save(flight);
        emitFlightChangeNotifications(saved, false, oldStatus, saved.getOperationStatus());
        log.info("Đã mở bán chuyến bay id={} ({})", id, saved.getFlightNumber());
        return flightMapper.toResponse(saved);
    }

    /** Đóng bán chuyến bay ({@code POST /api/admin/flights/{id}/deactivate}). */
    @Transactional
    public FlightResponse deactivate(Long id) {
        Flight flight = findOrThrow(id);
        flight.setSalesStatus(SalesStatus.CLOSED);
        flight.setUpdatedAt(LocalDateTime.now());

        Flight saved = flightRepository.save(flight);
        log.info("Đã đóng bán chuyến bay id={} ({})", id, saved.getFlightNumber());
        return flightMapper.toResponse(saved);
    }

    /** Xóa mềm chuyến bay. Từ chối nếu chuyến đã phát sinh đặt chỗ. */
    @Transactional
    public void delete(Long id) {
        Flight flight = findOrThrow(id);
        validateNoBooking(flight, "Chuyến bay đã phát sinh đặt chỗ — không thể xóa");
        flight.setIsDeleted(true);
        flight.setDeletedAt(LocalDateTime.now());
        flight.setSalesStatus(SalesStatus.CLOSED);
        flight.setUpdatedAt(LocalDateTime.now());
        flightRepository.save(flight);
        log.info("Xóa mềm chuyến bay id={} ({})", id, flight.getFlightNumber());
    }

    // ================= Helpers =================

    private Flight findOrThrow(Long id) {
        return flightRepository.findWithDetailsById(id)
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Chuyến bay không tồn tại"));
    }

    private FlightDetailResponse buildDetailResponse(Flight flight, boolean includePassengers) {
        long totalSeats = flightSeatRepository.countByFlightId(flight.getId());
        long availableSeats = flightSeatRepository.countByFlightIdAndStatus(
                flight.getId(), FlightSeatStatus.AVAILABLE);
        List<PricedFareResponse> fares = flightFareService.getPricedFares(flight.getId());
        List<FlightDetailResponse.FlightPassengerItem> passengers =
                includePassengers ? loadFlightPassengers(flight.getId()) : List.of();
        List<FlightResponse> supplementaryFlights = List.of();
        if (includePassengers && flight.getParentFlight() == null) {
            List<Flight> children = flightRepository
                    .findByParentFlightIdAndIsDeletedFalseOrderByScheduledDepartureAsc(flight.getId());
            if (children != null && !children.isEmpty()) {
                supplementaryFlights = mapFlightsWithSeatSummary(children);
            }
        }
        return flightMapper.toDetailResponse(
                flight, totalSeats, availableSeats, fares, passengers, supplementaryFlights);
    }

    private List<FlightDetailResponse.FlightPassengerItem> loadFlightPassengers(Long flightId) {
        if (passengerRepository == null) {
            return List.of();
        }
        List<com.example.domesticflightbookingwebbackend.entity.BookingSegment> segments =
                bookingSegmentRepository.findByFlightId(flightId);
        if (segments.isEmpty()) {
            return List.of();
        }

        List<Long> bookingIds = segments.stream()
                .map(s -> s.getBooking().getId())
                .distinct()
                .toList();

        Map<Long, List<com.example.domesticflightbookingwebbackend.entity.Passenger>> passengersByBooking =
                new java.util.HashMap<>();
        for (var p : passengerRepository.findByBookingIdInOrderByIdAsc(bookingIds)) {
            passengersByBooking.computeIfAbsent(p.getBooking().getId(), k -> new ArrayList<>()).add(p);
        }

        Map<Long, String> seatByPassenger = new java.util.HashMap<>();
        if (seatHoldRepository != null) {
            List<com.example.domesticflightbookingwebbackend.entity.SeatHold> holds =
                    seatHoldRepository.findByBookingIdInAndStatusIn(
                            bookingIds,
                            List.of(com.example.domesticflightbookingwebbackend.entity.SeatHoldStatus.HOLD,
                                    com.example.domesticflightbookingwebbackend.entity.SeatHoldStatus.CONFIRMED));
            for (var h : holds) {
                if (h.getFlightSeat() != null && h.getFlightSeat().getFlight().getId().equals(flightId)) {
                    seatByPassenger.put(h.getPassenger().getId(), h.getFlightSeat().getSeatCode());
                }
            }
        }

        List<FlightDetailResponse.FlightPassengerItem> result = new ArrayList<>();
        for (var seg : segments) {
            var b = seg.getBooking();
            // Bản nháp DRAFT chưa phải đơn đặt chỗ thật -> không hiện trong danh sách hành khách chuyến bay.
            if (b == null || b.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.DRAFT) {
                continue;
            }
            String orderCode = b.getOrderCode() != null && !b.getOrderCode().isBlank()
                    ? b.getOrderCode()
                    : "DH-" + b.getId();
            String pnrCode = b.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.CONFIRMED
                    ? b.getBookingCode()
                    : null;
            String fareName = seg.getFareClass() != null ? seg.getFareClass().getFareClassName() : "";
            for (var p : passengersByBooking.getOrDefault(b.getId(), List.of())) {
                result.add(new FlightDetailResponse.FlightPassengerItem(
                        orderCode,
                        pnrCode,
                        p.getFullName(),
                        p.getPassengerType().name(),
                        seatByPassenger.get(p.getId()),
                        fareName,
                        b.getStatus().name(),
                        b.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.CONFIRMED
                ));
            }
        }
        return result;
    }

    /**
     * Sinh số hiệu tự động theo quy ước {@code <mã hãng><STT>_<yyyyMMdd>}
     * (ví dụ {@code 9G401_20260701}). Với chuyến thường cùng tuyến/giờ ở ngày khác thì
     * tái dùng định danh cũ nếu chưa bị chiếm tại thời điểm đó; riêng chuyến bổ sung
     * ({@code parentFlight != null}) bắt buộc cấp số hiệu mới khác hoàn toàn chuyến gốc.
     */
    private String generateFlightNumber(Airline airline, FlightRequest request, Flight parentFlight) {
        LocalDateTime departure = request.scheduledDeparture();
        String ymd = departure.toLocalDate().format(FLIGHT_NUMBER_DATE);

        if (parentFlight == null) {
            List<String> sameSchedule = flightRepository.findFlightNumbersForSchedule(
                    airline.getId(), request.departureAirportId(), request.arrivalAirportId(),
                    departure.getHour(), departure.getMinute());
            for (String number : sameSchedule) {
                String base = baseDesignator(number);
                if (!base.isBlank()) {
                    String candidate = base + "_" + ymd;
                    if (!flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(
                            candidate, departure)) {
                        return candidate;
                    }
                }
            }
        }

        String prefix = airline.getAirlineCode().trim().toUpperCase();
        String parentBase = parentFlight != null ? baseDesignator(parentFlight.getFlightNumber()) : null;
        long sequence = flightRepository
                .findAllFlightNumbers(airline.getId())
                .stream()
                .mapToLong(this::trailingSequence)
                .max()
                .orElse(0L) + 1;
        String candidate = prefix + sequence + "_" + ymd;
        while ((parentBase != null && baseDesignator(candidate).equalsIgnoreCase(parentBase))
                || flightRepository.existsByFlightNumberIgnoreCaseAndScheduledDepartureAndIsDeletedFalse(
                candidate, departure)) {
            sequence++;
            candidate = prefix + sequence + "_" + ymd;
        }
        return candidate;
    }

    /** Bỏ hậu tố {@code _yyyyMMdd} để lấy phần định danh chuyến. */
    private String baseDesignator(String flightNumber) {
        int idx = flightNumber.indexOf('_');
        return idx > 0 ? flightNumber.substring(0, idx) : flightNumber;
    }

    /** Cụm số ở cuối định danh ({@code VNA401 -> 401}); không có số thì trả 0. */
    private long trailingSequence(String flightNumber) {
        String base = baseDesignator(flightNumber);
        int i = base.length();
        while (i > 0 && Character.isDigit(base.charAt(i - 1))) {
            i--;
        }
        if (i == base.length()) {
            return 0L;
        }
        try {
            return Long.parseLong(base.substring(i));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private void validateRouteAndSchedule(FlightRequest request) {
        if (request.departureAirportId().equals(request.arrivalAirportId())) {
            throw new BusinessException("Sân bay đi và sân bay đến không được trùng nhau");
        }
        if (!request.scheduledArrival().isAfter(request.scheduledDeparture())) {
            throw new BusinessException("Giờ đến dự kiến phải sau giờ khởi hành dự kiến");
        }
    }

    /**
     * Ràng buộc khung giờ bay nội địa: giờ đến cùng ngày khởi hành (ngày đến trước hoặc sau ngày đi
     * đều là sai dữ liệu) và thời gian bay không quá {@link FlightPolicy#MAX_FLIGHT_MINUTES} phút.
     */
    private void validateScheduleWindow(LocalDateTime departure, LocalDateTime arrival) {
        if (arrival.toLocalDate().isBefore(departure.toLocalDate())) {
            throw new BusinessException("Ngày đến dự kiến không được trước ngày khởi hành");
        }
        if (arrival.toLocalDate().isAfter(departure.toLocalDate())) {
            throw new BusinessException("Ngày đến dự kiến phải trùng ngày khởi hành "
                    + "(chuyến bay nội địa không bay qua ngày) — vui lòng kiểm tra lại giờ đến");
        }
        long minutes = Duration.between(departure, arrival).toMinutes();
        if (minutes > FlightPolicy.MAX_FLIGHT_MINUTES) {
            throw new BusinessException("Thời gian bay " + minutes + " phút vượt quá giới hạn "
                    + FlightPolicy.MAX_FLIGHT_MINUTES + " phút của tuyến nội địa");
        }
    }

    /**
     * Chỉ chuyến đang mở bán mới được cập nhật trạng thái vận hành (trừ hủy chuyến, và bước
     * Đã cất cánh → Đã hạ cánh vì chuyến đã tự đóng bán khi cất cánh).
     */
    private void validateSalesOpenForStatusChange(
            Flight flight, FlightOperationStatus oldStatus, FlightOperationStatus newStatus) {
        if (oldStatus == newStatus
                || newStatus == FlightOperationStatus.CANCELLED
                || oldStatus == FlightOperationStatus.DEPARTED) {
            return;
        }
        if (flight.getSalesStatus() != SalesStatus.OPEN) {
            throw new BusinessException("Chuyến bay chưa mở bán — chỉ được cập nhật trạng thái vận hành "
                    + "khi chuyến đang mở bán (có thể hủy chuyến bất cứ lúc nào chưa kết thúc)");
        }
    }

    private Airline resolveActiveAirline(Long airlineId) {
        Airline airline = airlineRepository.findById(airlineId)
                .filter(a -> !Boolean.TRUE.equals(a.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Hãng hàng không không tồn tại"));
        return validateActiveAirline(airline);
    }

    private Airline resolveActiveAirlineForUpdate(Long airlineId) {
        Airline airline = airlineRepository.findByIdForUpdate(airlineId)
                .filter(a -> !Boolean.TRUE.equals(a.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Hãng hàng không không tồn tại"));
        return validateActiveAirline(airline);
    }

    private Airline validateActiveAirline(Airline airline) {
        if (!Boolean.TRUE.equals(airline.getIsActive())) {
            throw new BusinessException("Hãng hàng không đang ngừng hoạt động: " + airline.getAirlineCode());
        }
        return airline;
    }

    private Aircraft resolveReadyAircraft(Long aircraftId) {
        Aircraft aircraft = aircraftRepository.findById(aircraftId)
                .filter(a -> !Boolean.TRUE.equals(a.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Máy bay không tồn tại"));
        if (!Boolean.TRUE.equals(aircraft.getIsActive())) {
            throw new BusinessException("Máy bay đang ngừng hoạt động: " + aircraft.getAircraftCode());
        }
        validateAircraftReady(aircraft);
        return aircraft;
    }

    /** Máy bay phải đã cấu hình sơ đồ ghế khớp với {@code seat_capacity} (API v0.4 mục 3 / DB v0.5 mục 5.7). */
    private void validateAircraftReady(Aircraft aircraft) {
        long configuredSeats = aircraftSeatRepository.countByAircraftId(aircraft.getId());
        if (configuredSeats != aircraft.getSeatCapacity()) {
            throw new BusinessException("Máy bay " + aircraft.getAircraftCode()
                    + " chưa có sơ đồ ghế đủ sức chứa (" + configuredSeats
                    + "/" + aircraft.getSeatCapacity() + " ghế)");
        }
    }

    private Airport resolveActiveAirport(Long airportId, String label) {
        Airport airport = airportRepository.findById(airportId)
                .filter(a -> !Boolean.TRUE.equals(a.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException(label + " không tồn tại"));
        if (!Boolean.TRUE.equals(airport.getIsActive())) {
            throw new BusinessException(label + " đang ngừng hoạt động: " + airport.getAirportCode());
        }
        return airport;
    }

    private Flight resolveParentFlight(
            Long parentFlightId,
            Long currentFlightId,
            Long airlineId,
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDateTime scheduledDeparture,
            boolean requireParentEligibility) {
        if (parentFlightId == null) {
            return null;
        }
        if (currentFlightId != null && currentFlightId.equals(parentFlightId)) {
            throw new BusinessException("Chuyến bay bổ sung không thể trỏ về chính nó");
        }
        Flight parent = flightRepository.findWithDetailsById(parentFlightId)
                .or(() -> flightRepository.findById(parentFlightId))
                .filter(f -> !Boolean.TRUE.equals(f.getIsDeleted()))
                .orElseThrow(() -> new ResourceNotFoundException("Chuyến bay gốc không tồn tại"));

        if (parent.getParentFlight() != null) {
            throw new BusinessException("Chuyến bay gốc đã là chuyến bổ sung — chỉ được chọn chuyến bay gốc cấp 1");
        }
        if (requireParentEligibility) {
            if (parent.getOperationStatus() == FlightOperationStatus.CANCELLED
                    || parent.getOperationStatus() == FlightOperationStatus.DRAFT
                    || parent.getOperationStatus() == FlightOperationStatus.DEPARTED
                    || parent.getOperationStatus() == FlightOperationStatus.ARRIVED) {
                throw new BusinessException("Chỉ được mở chuyến bổ sung từ chuyến bay gốc đã lên lịch, chưa cất cánh và chưa bị hủy");
            }
            if (parent.getSalesStatus() != SalesStatus.OPEN) {
                throw new BusinessException("Chuyến bay gốc chưa mở bán — chỉ được mở chuyến bổ sung từ chuyến đang mở bán");
            }
            FlightSeatRepository.FlightSeatSummary seatSummary = flightSeatRepository
                    .summarizeSeatsByFlightIds(List.of(parent.getId())).stream().findFirst().orElse(null);
            long totalSeats = seatSummary == null || seatSummary.getTotalSeats() == null ? 0L : seatSummary.getTotalSeats();
            long availableSeats = seatSummary == null || seatSummary.getAvailableSeats() == null
                    ? 0L : seatSummary.getAvailableSeats();
            if (!FlightPolicy.meetsSupplementaryThreshold(totalSeats, availableSeats)) {
                throw new BusinessException(String.format(
                        "Chuyến bay gốc mới lấp đầy %.1f%% — cần đạt tối thiểu %d%% số ghế mới được mở chuyến bổ sung",
                        FlightPolicy.occupancyPercent(totalSeats, availableSeats),
                        FlightPolicy.SUPPLEMENTARY_MIN_OCCUPANCY_PERCENT));
            }
        }
        if (!parent.getAirline().getId().equals(airlineId)) {
            throw new BusinessException("Chuyến bay bổ sung phải cùng hãng hàng không với chuyến gốc");
        }
        if (!parent.getDepartureAirport().getId().equals(departureAirportId)
                || !parent.getArrivalAirport().getId().equals(arrivalAirportId)) {
            throw new BusinessException("Chuyến bay bổ sung phải cùng chặng bay với chuyến gốc");
        }
        if (!parent.getScheduledDeparture().toLocalDate().equals(scheduledDeparture.toLocalDate())) {
            throw new BusinessException("Chuyến bay bổ sung phải khởi hành trong cùng ngày với chuyến gốc ("
                    + parent.getScheduledDeparture().toLocalDate() + ")");
        }
        return parent;
    }

    private String normalizeSeatFilter(String seatFilter) {
        if (seatFilter == null || seatFilter.isBlank()) {
            return "";
        }
        return switch (seatFilter.trim().toUpperCase()) {
            case "LOW_SEATS", "SOLD_OUT", "AVAILABLE" -> seatFilter.trim().toUpperCase();
            default -> "";
        };
    }

    private String resolveSeatSortMode(String sortParam) {
        if (sortParam == null || sortParam.isBlank()) {
            return null;
        }
        String[] parts = sortParam.trim().toLowerCase().split(",");
        String field = parts[0].trim();
        String dir = parts.length > 1 ? parts[1].trim() : "asc";
        return switch (field) {
            case "available_seats" -> "desc".equals(dir) ? "AVAIL_DESC" : "AVAIL_ASC";
            case "occupancy" -> "OCCUPANCY_DESC";
            default -> null;
        };
    }

    private void validateNoBooking(Flight flight, String message) {
        if (bookingSegmentRepository.existsByFlightId(flight.getId())) {
            throw new BusinessException(message);
        }
    }

    private void emitFlightChangeNotifications(
            Flight flight,
            boolean scheduleChanged,
            FlightOperationStatus oldStatus,
            FlightOperationStatus newStatus) {
        if (notificationService == null) {
            return;
        }
        boolean statusChanged = oldStatus != newStatus;
        boolean becameDelayed = oldStatus != FlightOperationStatus.DELAYED
                && newStatus == FlightOperationStatus.DELAYED;
        boolean becameCancelled = oldStatus != FlightOperationStatus.CANCELLED
                && newStatus == FlightOperationStatus.CANCELLED;

        if (!scheduleChanged && !statusChanged) {
            return;
        }

        List<com.example.domesticflightbookingwebbackend.entity.BookingSegment> segments =
                bookingSegmentRepository.findByFlightId(flight.getId());

        String adminFlightUrl = "/admin/flights/" + flight.getId();
        String reasonSuffix = flight.getStatusReason() != null && !flight.getStatusReason().isBlank()
                ? " Lý do: " + flight.getStatusReason() + "."
                : "";

        if (becameCancelled) {
            String title = "Chuyến bay " + flight.getFlightNumber() + " đã huỷ";
            String body = "Chuyến bay " + flight.getFlightNumber() + " khởi hành lúc "
                    + flight.getScheduledDeparture() + " đã bị huỷ." + reasonSuffix + " Vui lòng kiểm tra đặt chỗ.";
            String dedupe = "flight:" + flight.getId() + ":cancelled";
            notifyFlightAudience(
                    segments,
                    com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_CANCELLED,
                    title, body, adminFlightUrl, dedupe, true);
        } else if (becameDelayed) {
            String title = "Chuyến bay " + flight.getFlightNumber() + " bị tạm hoãn (DELAYED)";
            String body = "Chuyến bay " + flight.getFlightNumber() + " dự kiến khởi hành lúc "
                    + flight.getScheduledDeparture() + "." + reasonSuffix;
            String dedupe = "flight:" + flight.getId() + ":delayed:" + flight.getScheduledDeparture();
            notifyFlightAudience(
                    segments,
                    com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_DELAYED,
                    title, body, adminFlightUrl, dedupe, true);
        } else if (statusChanged) {
            String title = "Chuyến bay " + flight.getFlightNumber()
                    + " cập nhật trạng thái: " + operationStatusLabel(newStatus);
            String body = "Chuyến bay " + flight.getFlightNumber() + " (khởi hành "
                    + flight.getScheduledDeparture() + ") đã chuyển từ \""
                    + operationStatusLabel(oldStatus) + "\" sang \""
                    + operationStatusLabel(newStatus) + "\"." + reasonSuffix;
            String dedupe = "flight:" + flight.getId() + ":status:"
                    + (oldStatus == null ? "NONE" : oldStatus.name()) + "->" + newStatus.name()
                    + ":" + flight.getUpdatedAt();
            notifyFlightAudience(
                    segments,
                    com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_SCHEDULE_CHANGED,
                    title, body, adminFlightUrl, dedupe, false);
        } else if (scheduleChanged && !segments.isEmpty()) {
            String title = "Chuyến bay " + flight.getFlightNumber() + " đổi giờ khởi hành";
            String body = "Giờ khởi hành mới của chuyến " + flight.getFlightNumber() + " là "
                    + flight.getScheduledDeparture() + ".";
            String dedupe = "flight:" + flight.getId() + ":schedule:" + flight.getScheduledDeparture();
            notifyFlightAudience(
                    segments,
                    com.example.domesticflightbookingwebbackend.entity.NotificationType.FLIGHT_SCHEDULE_CHANGED,
                    title, body, adminFlightUrl, dedupe, false);
        }
    }

    private void notifyFlightAudience(
            List<com.example.domesticflightbookingwebbackend.entity.BookingSegment> segments,
            com.example.domesticflightbookingwebbackend.entity.NotificationType type,
            String title,
            String body,
            String adminFlightUrl,
            String dedupe,
            boolean includeClosedBookings) {
        notificationService.notifyStaffAndAdmins(type, title, body, adminFlightUrl, dedupe);
        java.util.Set<Long> notifiedBookingIds = new java.util.HashSet<>();
        for (var seg : segments) {
            var booking = seg.getBooking();
            if (booking == null || booking.getUser() == null
                    || booking.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.DRAFT) {
                // Bản nháp DRAFT không phải đơn thật -> không gửi thông báo thay đổi/hủy chuyến.
                continue;
            }
            if (booking.getId() != null && !notifiedBookingIds.add(booking.getId())) {
                continue;
            }
            if (!includeClosedBookings
                    && (booking.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.CANCELLED
                    || booking.getStatus() == com.example.domesticflightbookingwebbackend.entity.BookingStatus.EXPIRED)) {
                continue;
            }
            notificationService.notify(
                    booking.getUser().getId(),
                    type,
                    title, body, "/account/bookings/" + booking.getId(), dedupe);
        }
    }

    private String operationStatusLabel(FlightOperationStatus status) {
        if (status == null) {
            return "Không xác định";
        }
        return switch (status) {
            case DRAFT -> "Nháp";
            case SCHEDULED -> "Đúng giờ";
            case BOARDING -> "Đang lên tàu";
            case DELAYED -> "Chậm chuyến";
            case DEPARTED -> "Đã cất cánh";
            case ARRIVED -> "Đã hạ cánh";
            case CANCELLED -> "Đã hủy";
        };
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        return reason.trim();
    }

    private void validateStatusReason(FlightOperationStatus status, String reason) {
        if ((status == FlightOperationStatus.DELAYED || status == FlightOperationStatus.CANCELLED)
                && (reason == null || reason.isBlank())) {
            throw new BusinessException("Vui lòng nhập lý do khi cập nhật trạng thái chậm chuyến hoặc hủy chuyến");
        }
    }

    /**
     * Kiểm soát vòng đời chuyển trạng thái vận hành và ràng buộc thời gian thực tế:
     * không cho nhảy cóc sang Đã cất cánh / Đã hạ cánh khi chưa đến giờ bay hoặc từ trạng thái kết thúc.
     */
    private void validateOperationStatusTransition(
            FlightOperationStatus oldStatus,
            FlightOperationStatus newStatus,
            LocalDateTime scheduledDeparture) {
        if (oldStatus == null || oldStatus == newStatus) {
            return;
        }
        boolean allowed = switch (oldStatus) {
            case DRAFT -> newStatus == FlightOperationStatus.SCHEDULED
                    || newStatus == FlightOperationStatus.CANCELLED;
            case SCHEDULED -> newStatus == FlightOperationStatus.BOARDING
                    || newStatus == FlightOperationStatus.DELAYED
                    || newStatus == FlightOperationStatus.CANCELLED;
            case DELAYED -> newStatus == FlightOperationStatus.SCHEDULED
                    || newStatus == FlightOperationStatus.BOARDING
                    || newStatus == FlightOperationStatus.CANCELLED;
            case BOARDING -> newStatus == FlightOperationStatus.DELAYED
                    || newStatus == FlightOperationStatus.DEPARTED
                    || newStatus == FlightOperationStatus.CANCELLED;
            case DEPARTED -> newStatus == FlightOperationStatus.ARRIVED;
            case ARRIVED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessException("Không thể chuyển trạng thái chuyến bay từ \""
                    + operationStatusLabel(oldStatus) + "\" sang \"" + operationStatusLabel(newStatus) + "\"");
        }

        LocalDateTime now = LocalDateTime.now();
        if (newStatus == FlightOperationStatus.BOARDING
                && now.isBefore(scheduledDeparture.minusHours(3))) {
            throw new BusinessException("Chỉ được chuyển sang Đang lên tàu trong vòng 3 giờ trước giờ khởi hành");
        }
        if (newStatus == FlightOperationStatus.DEPARTED
                && now.isBefore(scheduledDeparture.minusMinutes(30))) {
            throw new BusinessException("Chưa đến thời điểm cất cánh — chỉ được chuyển sang Đã cất cánh từ 30 phút trước giờ khởi hành");
        }
        if (newStatus == FlightOperationStatus.ARRIVED && now.isBefore(scheduledDeparture)) {
            throw new BusinessException("Chuyến bay chưa đến giờ khởi hành, không thể cập nhật trạng thái Đã hạ cánh");
        }
    }

    private Specification<Flight> buildSpec(
            ListQuery query,
            Long airlineId,
            Long departureAirportId,
            Long arrivalAirportId,
            LocalDate departureDate,
            String operationStatus,
            String salesStatus,
            boolean publicOnly) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("isDeleted")));

            if (airlineId != null) {
                predicates.add(cb.equal(root.get("airline").get("id"), airlineId));
            }
            if (departureAirportId != null) {
                predicates.add(cb.equal(root.get("departureAirport").get("id"), departureAirportId));
            }
            if (arrivalAirportId != null) {
                predicates.add(cb.equal(root.get("arrivalAirport").get("id"), arrivalAirportId));
            }
            if (departureDate != null) {
                LocalDateTime start = departureDate.atStartOfDay();
                LocalDateTime end = departureDate.plusDays(1).atStartOfDay();
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledDeparture"), start));
                predicates.add(cb.lessThan(root.get("scheduledDeparture"), end));
            }
            if (operationStatus != null && !operationStatus.isBlank()) {
                predicates.add(cb.equal(
                        root.get("operationStatus"),
                        FlightOperationStatus.valueOf(operationStatus.trim().toUpperCase())));
            }
            if (salesStatus != null && !salesStatus.isBlank()) {
                predicates.add(cb.equal(
                        root.get("salesStatus"),
                        SalesStatus.valueOf(salesStatus.trim().toUpperCase())));
            }
            if (publicOnly) {
                predicates.add(cb.notEqual(root.get("operationStatus"), FlightOperationStatus.CANCELLED));
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledDeparture"), LocalDateTime.now()));
            }

            String keyword = query.getKeywordOrNull();
            if (keyword != null) {
                String like = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("flightNumber")), like),
                        cb.like(cb.lower(root.get("airline").get("airlineCode")), like),
                        cb.like(cb.lower(root.get("airline").get("airlineName")), like),
                        cb.like(cb.lower(root.get("departureAirport").get("airportCode")), like),
                        cb.like(cb.lower(root.get("arrivalAirport").get("airportCode")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
