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
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.exception.BookingException;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.BookingRepository;

@Service
@Transactional
public class BookingServiceImpl implements BookingService {

    private static final Logger logger = LoggerFactory.getLogger(BookingServiceImpl.class);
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

    @Override
    public BookingResponse saveBooking(
            BookingRequest request, Long requesterUserId, boolean administrator) {

        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new BookingException("Start date and end date are required");
        }
        if (request.getVehicleId() == null) {
            throw new BookingException("Vehicle ID is required");
        }

        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BookingException("End date must be after start date");
        }

        Long targetUserId = targetUserId(request, requesterUserId, administrator);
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

        if (!checkAvailability(request.getVehicleId(), request.getStartDate(), request.getEndDate())) {
            throw new BookingException("Vehicle is already booked for the selected dates");
        }

        long days = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate());

        if (days <= 0) {
            throw new BookingException("Booking duration must be at least one day");
        }

        Double totalAmount = vehicle.getPricePerDay() * days;

        Booking booking = new Booking();
        booking.setUserId(targetUserId);
        booking.setVehicleId(request.getVehicleId());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setStatus("CONFIRMED");
        booking.setTotalAmount(totalAmount);

        Booking savedBooking = bookingRepository.save(booking);

        synchronizeVehicleStatus(savedBooking.getVehicleId());

        return convertToResponse(savedBooking);
    }

    @Override
    public List<BookingResponse> getAllBookings() {
        List<Booking> bookings = bookingRepository.findAll();
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public BookingResponse getBookingById(Long id, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        assertBookingAccess(booking, requesterUserId, administrator);
        return convertToResponse(booking);
    }

    @Override
    public BookingResponse updateBooking(
            Long id, BookingRequest request, Long requesterUserId, boolean administrator) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        assertBookingAccess(booking, requesterUserId, administrator);

        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new BookingException("Start date and end date are required");
        }
        if (request.getVehicleId() == null) {
            throw new BookingException("Vehicle ID is required");
        }

        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BookingException("End date must be after start date");
        }

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus()) ||
                "CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Completed or cancelled booking cannot be updated");
        }

        Long targetUserId = targetUserId(request, requesterUserId, administrator);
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

        long days = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate());

        Long previousVehicleId = booking.getVehicleId();
        booking.setUserId(targetUserId);
        booking.setVehicleId(request.getVehicleId());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setTotalAmount(vehicle.getPricePerDay() * days);

        Booking updatedBooking = bookingRepository.save(booking);

        synchronizeVehicleStatus(previousVehicleId);
        if (!previousVehicleId.equals(updatedBooking.getVehicleId())) {
            synchronizeVehicleStatus(updatedBooking.getVehicleId());
        }

        return convertToResponse(updatedBooking);
    }

    @Override
    public String deleteBooking(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id : " + id));

        if ("ACTIVE".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Active booking cannot be deleted");
        }

        Long vehicleId = booking.getVehicleId();
        lockVehicle(vehicleId);
        bookingRepository.delete(booking);
        synchronizeVehicleStatus(vehicleId);

        return "Booking deleted successfully";
    }

    @Override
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
    public List<BookingResponse> getAllBookingsByVehicleId(Long vehicleId) {
        List<Booking> bookings = bookingRepository.findByVehicleId(vehicleId);
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<BookingResponse> getAllBookingsByStatus(String status) {
        List<Booking> bookings = bookingRepository.findByStatus(status.toUpperCase());
        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public boolean checkAvailability(Long vehicleId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BookingException("Start date and end date are required");
        }

        if (!endDate.isAfter(startDate)) {
            throw new BookingException("End date must be after start date");
        }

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

    @Override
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

        synchronizeVehicleStatus(booking.getVehicleId());

        return convertToResponse(updatedBooking);
    }

    @Override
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

        synchronizeVehicleStatus(booking.getVehicleId());

        return convertToResponse(updatedBooking);
    }

    @Override
    public void reconcileVehicleStatuses() {
        for (Long vehicleId : bookingRepository.findDistinctVehicleIds()) {
            try {
                lockVehicle(vehicleId);
                synchronizeVehicleStatus(vehicleId);
            } catch (DownstreamServiceException ex) {
                logger.error("Could not reconcile vehicle status for vehicle {}", vehicleId, ex);
            }
        }
    }

    private Long targetUserId(BookingRequest request, Long requesterUserId, boolean administrator) {
        if (administrator) {
            if (request.getUserId() == null) {
                throw new BookingException("User ID is required for administrator-created bookings");
            }
            return request.getUserId();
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

        boolean hasActiveBooking = !bookingRepository
                .findByVehicleIdAndStatusIn(vehicleId, ACTIVE_BOOKING_STATUSES)
                .isEmpty();
        String desiredStatus = hasActiveBooking ? "BOOKED" : "AVAILABLE";
        if (!desiredStatus.equals(currentStatus)) {
            vehicleClient.updateVehicleStatus(vehicleId, desiredStatus);
        }
    }

    private BookingResponse convertToResponse(Booking booking) {
        BookingResponse response = new BookingResponse();
        response.setId(booking.getId());
        response.setUserId(booking.getUserId());
        response.setVehicleId(booking.getVehicleId());
        response.setStartDate(booking.getStartDate());
        response.setEndDate(booking.getEndDate());
        response.setStatus(booking.getStatus());
        response.setTotalAmount(booking.getTotalAmount());
        response.setCreatedAt(booking.getCreatedAt());
        response.setUpdatedAt(booking.getUpdatedAt());
        return response;
    }
}
