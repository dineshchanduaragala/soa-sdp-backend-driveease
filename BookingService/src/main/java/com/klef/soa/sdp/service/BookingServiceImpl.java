package com.klef.soa.sdp.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.client.UserClient;
import com.klef.soa.sdp.client.VehicleClient;
import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.BookingResponse;
import com.klef.soa.sdp.dto.BookingUpdateRequest;
import com.klef.soa.sdp.dto.TripCostResponse;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.exception.BookingException;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.BookingRepository;

@Service
public class BookingServiceImpl implements BookingService {

    private static final Logger logger = LoggerFactory.getLogger(BookingServiceImpl.class);
    private static final double DEFAULT_RATE_PER_KM = 12.0;
    private static final double EXTRA_PASSENGER_FEE = 100.0;
    private static final int INCLUDED_PASSENGERS = 2;
    private static final Set<String> ACTIVE_BOOKING_STATUSES =
            Set.of("PENDING", "CONFIRMED", "ACTIVE");
    private static final Set<String> UNAVAILABLE_VEHICLE_STATUSES =
            Set.of("RENTED", "MAINTENANCE", "OUT_OF_SERVICE", "DECOMMISSIONED");

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private VehicleClient vehicleClient;

    @Autowired
    private UserClient userClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionRunner transactionRunner;

    @Override
    @Transactional
    public BookingResponse saveBooking(
            BookingRequest request, Long requesterUserId, boolean administrator) {

        validateDateRange(request.getStartDate(), request.getEndDate());
        if (request.getVehicleId() == null) {
            throw new BookingException("Vehicle ID is required");
        }

        Long targetUserId = targetUserId(request.getUserId(), requesterUserId, administrator);
        UserResponse user = userClient.getUserById(targetUserId);
        if (user == null || user.getId() == null) {
            throw new ResourceNotFoundException("User not found with id : " + targetUserId);
        }

        lockVehicle(request.getVehicleId());
        VehicleResponse vehicle = vehicleClient.getVehicleById(request.getVehicleId());

        if (vehicle == null) {
            throw new ResourceNotFoundException("Vehicle not found with id : " + request.getVehicleId());
        }

        if (isVehicleUnavailable(vehicle.getStatus())) {
            throw new BookingException("Vehicle is currently under " + vehicle.getStatus() + " and unavailable for booking");
        }

        if (!hasNoOverlappingActiveBookings(request.getVehicleId(), request.getStartDate(), request.getEndDate())) {
            throw new BookingException("Vehicle is already booked for the selected dates");
        }

        String source = requireText(request.getSource(), "Source is required");
        String destination = requireText(request.getDestination(), "Destination is required");
        int noOfPassengers = validatePassengers(request.getNoOfPassengers(), vehicle);
        TripCostResponse cost = computeTripCost(
                vehicle, source, destination, request.getStartDate(), request.getEndDate(),
                noOfPassengers, request.getDistanceKm());

        Booking booking = new Booking();
        booking.setUserId(targetUserId);
        booking.setVehicleId(request.getVehicleId());
        booking.setAssignedDriverId(vehicle.getAssignedDriverId());
        booking.setSource(source);
        booking.setDestination(destination);
        booking.setNoOfPassengers(noOfPassengers);
        booking.setDistanceKm(cost.getDistanceKm());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setStatus("CONFIRMED");
        booking.setTotalAmount(cost.getTotalCost());

        Booking savedBooking = bookingRepository.save(booking);

        synchronizeVehicleStatus(savedBooking.getVehicleId());

        return convertToResponse(savedBooking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings() {
        List<Booking> bookings = bookingRepository.findAll();
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        assertBookingAccess(booking, requesterUserId, administrator);
        return convertToResponse(booking);
    }

    @Override
    @Transactional
    public BookingResponse updateBooking(
            Long id, BookingRequest request, Long requesterUserId, boolean administrator) {
        BookingUpdateRequest updateRequest = new BookingUpdateRequest(
                request.getUserId(),
                request.getVehicleId(),
                request.getSource(),
                request.getDestination(),
                request.getNoOfPassengers(),
                request.getDistanceKm(),
                request.getStartDate(),
                request.getEndDate());
        return updateBooking(id, updateRequest, requesterUserId, administrator);
    }

    @Override
    @Transactional
    public BookingResponse updateBooking(
            Long id, BookingUpdateRequest request, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        assertBookingAccess(booking, requesterUserId, administrator);

        validateDateRange(request.getStartDate(), request.getEndDate());
        if (request.getVehicleId() == null) {
            throw new BookingException("Vehicle ID is required");
        }

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus()) ||
                "CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Completed or cancelled booking cannot be updated");
        }

        Long targetUserId = administrator
                ? (request.getUserId() != null ? request.getUserId() : booking.getUserId())
                : requireRequesterUserId(requesterUserId);
        UserResponse user = userClient.getUserById(targetUserId);
        if (user == null || user.getId() == null) {
            throw new ResourceNotFoundException("User not found with id : " + targetUserId);
        }

        lockVehicles(booking.getVehicleId(), request.getVehicleId());
        VehicleResponse vehicle = vehicleClient.getVehicleById(request.getVehicleId());
        if (vehicle == null) {
            throw new ResourceNotFoundException("Vehicle not found with id : " + request.getVehicleId());
        }
        if (isVehicleUnavailable(vehicle.getStatus())) {
            throw new BookingException(
                    "Vehicle is currently under " + vehicle.getStatus() + " and unavailable for booking");
        }

        if (!request.getVehicleId().equals(booking.getVehicleId()) ||
                !request.getStartDate().equals(booking.getStartDate()) ||
                !request.getEndDate().equals(booking.getEndDate())) {

            List<Booking> overlappingBookings = bookingRepository
                    .findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                            request.getVehicleId(),
                            request.getEndDate(),
                            request.getStartDate());

            boolean conflict = overlappingBookings.stream()
                    .anyMatch(existingBooking ->
                            !existingBooking.getId().equals(id) &&
                            ACTIVE_BOOKING_STATUSES.contains(existingBooking.getStatus().toUpperCase()));

            if (conflict) {
                throw new BookingException("Vehicle is already booked for the selected dates");
            }
        }

        String resolvedSource = (request.getSource() != null && !request.getSource().isBlank())
                ? request.getSource().trim()
                : (booking.getSource() != null ? booking.getSource() : "City Center");
        String resolvedDestination = (request.getDestination() != null && !request.getDestination().isBlank())
                ? request.getDestination().trim()
                : (booking.getDestination() != null ? booking.getDestination() : "Airport Hub");
        int resolvedPassengers = request.getNoOfPassengers() != null
                ? request.getNoOfPassengers()
                : (booking.getNoOfPassengers() != null ? booking.getNoOfPassengers() : 1);
        resolvedPassengers = validatePassengers(resolvedPassengers, vehicle);
        Double resolvedDistance = request.getDistanceKm() != null
                ? request.getDistanceKm()
                : booking.getDistanceKm();

        TripCostResponse cost = computeTripCost(
                vehicle, resolvedSource, resolvedDestination,
                request.getStartDate(), request.getEndDate(),
                resolvedPassengers, resolvedDistance);

        Long previousVehicleId = booking.getVehicleId();
        booking.setUserId(targetUserId);
        booking.setVehicleId(request.getVehicleId());
        booking.setAssignedDriverId(vehicle.getAssignedDriverId());
        booking.setSource(resolvedSource);
        booking.setDestination(resolvedDestination);
        booking.setNoOfPassengers(resolvedPassengers);
        booking.setDistanceKm(cost.getDistanceKm());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setTotalAmount(cost.getTotalCost());

        Booking updatedBooking = bookingRepository.save(booking);

        synchronizeVehicleStatus(previousVehicleId);
        if (!previousVehicleId.equals(updatedBooking.getVehicleId())) {
            synchronizeVehicleStatus(updatedBooking.getVehicleId());
        }

        return convertToResponse(updatedBooking);
    }

    @Override
    @Transactional
    public String deleteBooking(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        if (booking.getStatus() != null
                && ACTIVE_BOOKING_STATUSES.contains(booking.getStatus().toUpperCase())) {
            throw new BookingException("Active booking cannot be deleted");
        }

        Long vehicleId = booking.getVehicleId();
        lockVehicle(vehicleId);
        bookingRepository.delete(booking);
        synchronizeVehicleStatus(vehicleId);

        return "Booking deleted successfully";
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookingsByUserId(
            Long userId, Long requesterUserId, boolean administrator) {
        if (!administrator) {
            userId = requireRequesterUserId(requesterUserId);
        } else if (userId == null) {
            throw new BookingException("User ID is required when an administrator filters bookings");
        }
        List<Booking> bookings = bookingRepository.findByUserId(userId);
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookingsByVehicleId(Long vehicleId) {
        List<Booking> bookings = bookingRepository.findByVehicleId(vehicleId);
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookingsByStatus(String status) {
        List<Booking> bookings = bookingRepository.findByStatus(status.toUpperCase());
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean checkAvailability(Long vehicleId, LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);

        VehicleResponse vehicle = vehicleClient.getVehicleById(vehicleId);
        if (vehicle == null) {
            throw new ResourceNotFoundException("Vehicle not found with id : " + vehicleId);
        }
        if (isVehicleUnavailable(vehicle.getStatus())) {
            return false;
        }

        return hasNoOverlappingActiveBookings(vehicleId, startDate, endDate);
    }

    @Override
    @Transactional
    public BookingResponse cancelBooking(Long id, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));
        assertBookingAccess(booking, requesterUserId, administrator);
        lockVehicle(booking.getVehicleId());

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Booking is already cancelled");
        }

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Completed booking cannot be cancelled");
        }

        booking.setStatus("CANCELLED");
        Booking updatedBooking = bookingRepository.save(booking);

        vehicleClient.assignTrip(booking.getVehicleId(), null);
        synchronizeVehicleStatus(booking.getVehicleId());

        return convertToResponse(updatedBooking);
    }

    @Override
    @Transactional
    public BookingResponse startTrip(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));
        lockVehicle(booking.getVehicleId());

        if (!"CONFIRMED".equalsIgnoreCase(booking.getStatus())
                && !"PENDING".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Only pending or confirmed bookings can be started");
        }

        VehicleResponse vehicle = vehicleClient.getVehicleById(booking.getVehicleId());
        if (vehicle == null) {
            throw new ResourceNotFoundException("Vehicle not found with id : " + booking.getVehicleId());
        }
        if (vehicle.getAssignedDriverId() == null) {
            throw new BookingException("A driver must be assigned to the vehicle before starting the trip");
        }

        booking.setAssignedDriverId(vehicle.getAssignedDriverId());
        booking.setStatus("ACTIVE");
        Booking updatedBooking = bookingRepository.save(booking);

        vehicleClient.assignTrip(booking.getVehicleId(), updatedBooking.getId());
        synchronizeVehicleStatus(booking.getVehicleId());

        return convertToResponse(updatedBooking);
    }

    @Override
    @Transactional
    public BookingResponse returnVehicle(Long id, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));
        assertBookingAccess(booking, requesterUserId, administrator);
        lockVehicle(booking.getVehicleId());

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Vehicle has already been returned for this booking");
        }

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Cancelled booking cannot be returned");
        }

        booking.setStatus("COMPLETED");
        Booking updatedBooking = bookingRepository.save(booking);

        vehicleClient.assignTrip(booking.getVehicleId(), null);
        synchronizeVehicleStatus(booking.getVehicleId());

        return convertToResponse(updatedBooking);
    }

    @Override
    @Transactional(readOnly = true)
    public TripCostResponse calculateTripCost(
            Long vehicleId,
            String source,
            String destination,
            LocalDate startDate,
            LocalDate endDate,
            Integer noOfPassengers,
            Double distanceKm) {
        validateDateRange(startDate, endDate);
        String resolvedSource = requireText(source, "Source is required");
        String resolvedDestination = requireText(destination, "Destination is required");

        VehicleResponse vehicle = vehicleClient.getVehicleById(vehicleId);
        if (vehicle == null) {
            throw new ResourceNotFoundException("Vehicle not found with id : " + vehicleId);
        }
        int passengers = validatePassengers(noOfPassengers, vehicle);
        return computeTripCost(
                vehicle, resolvedSource, resolvedDestination, startDate, endDate, passengers, distanceKm);
    }

    @Override
    public void reconcileVehicleStatuses() {
        for (Long vehicleId : bookingRepository.findDistinctVehicleIds()) {
            try {
                transactionRunner.runInTransaction(() -> {
                    lockVehicle(vehicleId);
                    synchronizeVehicleStatus(vehicleId);
                });
            } catch (DownstreamServiceException | ResourceNotFoundException ex) {
                logger.error("Could not reconcile vehicle status for vehicle {}", vehicleId, ex);
            }
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BookingException("Start date and end date are required");
        }
        if (!endDate.isAfter(startDate)) {
            throw new BookingException("End date must be after start date");
        }
    }

    private boolean hasNoOverlappingActiveBookings(Long vehicleId, LocalDate startDate, LocalDate endDate) {
        List<Booking> bookings = bookingRepository
                .findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                        vehicleId,
                        endDate,
                        startDate);

        for (Booking booking : bookings) {
            if (ACTIVE_BOOKING_STATUSES.contains(booking.getStatus().toUpperCase())) {
                return false;
            }
        }
        return true;
    }

    private Long targetUserId(Long requestedUserId, Long requesterUserId, boolean administrator) {
        if (administrator) {
            if (requestedUserId == null) {
                throw new BookingException("User ID is required for administrator-created bookings");
            }
            return requestedUserId;
        }
        return requireRequesterUserId(requesterUserId);
    }

    private Long requireRequesterUserId(Long requesterUserId) {
        if (requesterUserId == null) {
            throw new AccessDeniedException("Authenticated user ID is missing from the access token");
        }
        return requesterUserId;
    }

    private void assertBookingAccess(Booking booking, Long requesterUserId, boolean administrator) {
        if (!administrator && !booking.getUserId().equals(requireRequesterUserId(requesterUserId))) {
            throw new AccessDeniedException("Customers can only access their own bookings");
        }
    }

    private boolean isVehicleUnavailable(String status) {
        return status != null && UNAVAILABLE_VEHICLE_STATUSES.contains(status.toUpperCase());
    }

    private void lockVehicles(Long firstVehicleId, Long secondVehicleId) {
        List<Long> vehicleIds = new ArrayList<>(List.of(firstVehicleId, secondVehicleId))
                .stream()
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
        vehicleIds.sort(Long::compareTo);
        vehicleIds.forEach(this::lockVehicle);
    }

    private void lockVehicle(Long vehicleId) {
        jdbcTemplate.queryForObject(
                "SELECT pg_advisory_xact_lock(?) IS NULL",
                Boolean.class,
                vehicleId);
    }

    private void synchronizeVehicleStatus(Long vehicleId) {
        VehicleResponse vehicle = vehicleClient.getVehicleById(vehicleId);
        if (vehicle == null || vehicle.getStatus() == null) {
            throw new DownstreamServiceException("Vehicle Service returned no status for vehicle " + vehicleId);
        }

        String currentStatus = vehicle.getStatus().toUpperCase();
        if (!"AVAILABLE".equals(currentStatus)
                && !"BOOKED".equals(currentStatus)
                && !"RENTED".equals(currentStatus)) {
            return;
        }

        List<Booking> activeBookings = bookingRepository
                .findByVehicleIdAndStatusIn(vehicleId, ACTIVE_BOOKING_STATUSES);
        boolean hasInTransitTrip = activeBookings.stream()
                .anyMatch(b -> "ACTIVE".equalsIgnoreCase(b.getStatus()));
        String desiredStatus = hasInTransitTrip
                ? "RENTED"
                : (!activeBookings.isEmpty() ? "BOOKED" : "AVAILABLE");
        if (!desiredStatus.equals(currentStatus)) {
            vehicleClient.updateVehicleStatus(vehicleId, desiredStatus);
        }
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BookingException(message);
        }
        return value.trim();
    }

    private int validatePassengers(Integer noOfPassengers, VehicleResponse vehicle) {
        if (noOfPassengers == null || noOfPassengers < 1) {
            throw new BookingException("Number of passengers must be at least 1");
        }
        if (vehicle.getSeatingCapacity() != null && noOfPassengers > vehicle.getSeatingCapacity()) {
            throw new BookingException(
                    "Number of passengers (" + noOfPassengers
                            + ") exceeds vehicle seating capacity (" + vehicle.getSeatingCapacity() + ")");
        }
        return noOfPassengers;
    }

    private TripCostResponse computeTripCost(
            VehicleResponse vehicle,
            String source,
            String destination,
            LocalDate startDate,
            LocalDate endDate,
            int noOfPassengers,
            Double distanceKm) {
        long days = ChronoUnit.DAYS.between(startDate, endDate);
        if (days <= 0) {
            throw new BookingException("Booking duration must be at least one day");
        }
        if (vehicle.getPricePerDay() == null || vehicle.getPricePerDay() <= 0) {
            throw new BookingException("Vehicle daily rate is not configured");
        }
        if (distanceKm != null && distanceKm < 0) {
            throw new BookingException("Distance cannot be negative");
        }

        double baseRentalCost = vehicle.getPricePerDay() * days;
        double ratePerKm = (vehicle.getPricePerKm() != null && vehicle.getPricePerKm() > 0)
                ? vehicle.getPricePerKm()
                : DEFAULT_RATE_PER_KM;
        double effectiveDistance = distanceKm != null ? distanceKm : 0.0;
        double distanceCost = effectiveDistance * ratePerKm;
        double passengerSurcharge = Math.max(0, noOfPassengers - INCLUDED_PASSENGERS) * EXTRA_PASSENGER_FEE;
        double totalCost = baseRentalCost + distanceCost + passengerSurcharge;

        return TripCostResponse.builder()
                .vehicleId(vehicle.getId())
                .source(source)
                .destination(destination)
                .days(days)
                .noOfPassengers(noOfPassengers)
                .distanceKm(distanceKm)
                .baseRentalCost(baseRentalCost)
                .distanceCost(distanceCost)
                .passengerSurcharge(passengerSurcharge)
                .totalCost(totalCost)
                .build();
    }

    private BookingResponse convertToResponse(Booking booking) {
        BookingResponse response = new BookingResponse();
        response.setId(booking.getId());
        response.setUserId(booking.getUserId());
        response.setVehicleId(booking.getVehicleId());
        response.setAssignedDriverId(booking.getAssignedDriverId());
        response.setSource(booking.getSource());
        response.setDestination(booking.getDestination());
        response.setNoOfPassengers(booking.getNoOfPassengers());
        response.setDistanceKm(booking.getDistanceKm());
        response.setStartDate(booking.getStartDate());
        response.setEndDate(booking.getEndDate());
        response.setStatus(booking.getStatus());
        response.setTotalAmount(booking.getTotalAmount());
        response.setCreatedAt(booking.getCreatedAt());
        response.setUpdatedAt(booking.getUpdatedAt());
        return response;
    }
}
