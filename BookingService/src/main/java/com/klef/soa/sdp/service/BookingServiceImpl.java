package com.klef.soa.sdp.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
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
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.BookingRepository;

@Service
@Transactional
public class BookingServiceImpl implements BookingService {

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private VehicleClient vehicleClient;

    @Autowired
    private UserClient userClient;

    @Override
    public BookingResponse saveBooking(BookingRequest request) {

        if (request.getUserId() == null) {
            throw new BookingException("User ID is required");
        }

        if (request.getStartDate() == null ||
                request.getEndDate() == null) {
            throw new BookingException(
                    "Start date and end date are required");
        }

        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BookingException(
                    "End date must be after start date");
        }

        // Validate user existence through Feign Client (protected by Resilience4j Circuit Breaker)
        UserResponse user = null;
        try {
            user = userClient.getUserById(request.getUserId());
        } catch (Exception e) {
            throw new ResourceNotFoundException(
                    "User not found with id : " + request.getUserId());
        }

        if (user == null || user.getId() == null) {
            throw new ResourceNotFoundException(
                    "User not found with id : " + request.getUserId());
        }

        // Fetch vehicle details through Feign Client (protected by Resilience4j Circuit Breaker)
        VehicleResponse vehicle = vehicleClient.getVehicleById(request.getVehicleId());

        if (vehicle == null) {
            throw new ResourceNotFoundException(
                    "Vehicle not found with id : "
                            + request.getVehicleId());
        }

        if (vehicle.getStatus() != null &&
                ("MAINTENANCE".equalsIgnoreCase(vehicle.getStatus()) ||
                 "OUT_OF_SERVICE".equalsIgnoreCase(vehicle.getStatus()) ||
                 "DECOMMISSIONED".equalsIgnoreCase(vehicle.getStatus()))) {
            throw new BookingException(
                    "Vehicle is currently under " + vehicle.getStatus() + " and unavailable for booking");
        }

        if (!checkAvailability(
                request.getVehicleId(),
                request.getStartDate(),
                request.getEndDate())) {
            throw new BookingException(
                    "Vehicle is already booked for the selected dates");
        }

        long days = ChronoUnit.DAYS.between(
                request.getStartDate(),
                request.getEndDate());

        if (days <= 0) {
            throw new BookingException(
                    "Booking duration must be at least one day");
        }

        Double totalAmount =
                vehicle.getPricePerDay() * days;

        Booking booking = new Booking();

        booking.setUserId(request.getUserId());
        booking.setVehicleId(request.getVehicleId());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setStatus("CONFIRMED");
        booking.setTotalAmount(totalAmount);

        Booking savedBooking =
                bookingRepository.save(booking);

        // Update Vehicle status to BOOKED via Feign Client (protected by Resilience4j Circuit Breaker)
        vehicleClient.updateVehicleStatus(savedBooking.getVehicleId(), "BOOKED");

        return convertToResponse(savedBooking);
    }

    @Override
    public List<BookingResponse> getAllBookings() {

        List<Booking> bookings =
                bookingRepository.findAll();

        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public BookingResponse getBookingById(Long id) {

        Booking booking =
                bookingRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Booking not found with id : "
                                                + id));

        return convertToResponse(booking);
    }

    @Override
    public BookingResponse updateBooking(
            Long id,
            BookingRequest request) {

        Booking booking =
                bookingRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Booking not found with id : "
                                                + id));

        if (request.getUserId() == null) {
            throw new BookingException("User ID is required");
        }

        if (request.getStartDate() == null ||
                request.getEndDate() == null) {
            throw new BookingException(
                    "Start date and end date are required");
        }

        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BookingException(
                    "End date must be after start date");
        }

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus()) ||
                "CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException(
                    "Completed or cancelled booking cannot be updated");
        }

        // Validate user existence through Feign Client (protected by Resilience4j Circuit Breaker)
        UserResponse user;
        try {
            user = userClient.getUserById(request.getUserId());
        } catch (Exception e) {
            throw new ResourceNotFoundException(
                    "User not found with id : " + request.getUserId());
        }

        if (user == null || user.getId() == null) {
            throw new ResourceNotFoundException(
                    "User not found with id : " + request.getUserId());
        }

        VehicleResponse vehicle;

        try {
            vehicle = vehicleClient.getVehicleById(
                    request.getVehicleId());
        } catch (Exception e) {
            throw new ResourceNotFoundException(
                    "Vehicle not found with id : "
                            + request.getVehicleId());
        }

        if (vehicle == null) {
            throw new ResourceNotFoundException(
                    "Vehicle not found with id : "
                            + request.getVehicleId());
        }

        if (!request.getVehicleId().equals(booking.getVehicleId()) ||
                !request.getStartDate().equals(booking.getStartDate()) ||
                !request.getEndDate().equals(booking.getEndDate())) {

            List<Booking> overlappingBookings =
                    bookingRepository
                            .findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                                    request.getVehicleId(),
                                    request.getEndDate(),
                                    request.getStartDate());

            boolean conflict =
                    overlappingBookings.stream()
                            .anyMatch(existingBooking ->
                                    !existingBooking.getId().equals(id)
                                            &&
                                    ("PENDING".equalsIgnoreCase(
                                            existingBooking.getStatus())
                                            ||
                                     "CONFIRMED".equalsIgnoreCase(
                                             existingBooking.getStatus())
                                            ||
                                     "ACTIVE".equalsIgnoreCase(
                                             existingBooking.getStatus())));

            if (conflict) {
                throw new BookingException(
                        "Vehicle is already booked for the selected dates");
            }
        }

        long days = ChronoUnit.DAYS.between(
                request.getStartDate(),
                request.getEndDate());

        booking.setUserId(request.getUserId());
        booking.setVehicleId(request.getVehicleId());
        booking.setStartDate(request.getStartDate());
        booking.setEndDate(request.getEndDate());
        booking.setTotalAmount(
                vehicle.getPricePerDay() * days);

        Booking updatedBooking =
                bookingRepository.save(booking);

        return convertToResponse(updatedBooking);
    }

    @Override
    public String deleteBooking(Long id) {

        Booking booking =
                bookingRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Booking not found with id : "
                                                + id));

        if ("ACTIVE".equalsIgnoreCase(
                booking.getStatus())) {
            throw new BookingException(
                    "Active booking cannot be deleted");
        }

        bookingRepository.delete(booking);

        return "Booking deleted successfully";
    }

    @Override
    public List<BookingResponse> getAllBookingsByUserId(
            Long userId) {

        List<Booking> bookings =
                bookingRepository.findByUserId(userId);

        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<BookingResponse> getAllBookingsByVehicleId(
            Long vehicleId) {

        List<Booking> bookings =
                bookingRepository.findByVehicleId(vehicleId);

        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<BookingResponse> getAllBookingsByStatus(
            String status) {

        List<Booking> bookings =
                bookingRepository.findByStatus(
                        status.toUpperCase());

        return bookings.stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public boolean checkAvailability(
            Long vehicleId,
            LocalDate startDate,
            LocalDate endDate) {

        if (startDate == null ||
                endDate == null) {
            throw new BookingException(
                    "Start date and end date are required");
        }

        if (!endDate.isAfter(startDate)) {
            throw new BookingException(
                    "End date must be after start date");
        }

        List<Booking> bookings =
                bookingRepository
                        .findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                                vehicleId,
                                endDate,
                                startDate);

        for (Booking booking : bookings) {

            if ("PENDING".equalsIgnoreCase(
                    booking.getStatus())
                    ||
                    "CONFIRMED".equalsIgnoreCase(
                            booking.getStatus())
                    ||
                    "ACTIVE".equalsIgnoreCase(
                            booking.getStatus())) {

                return false;
            }
        }

        return true;
    }

    @Override
    public BookingResponse cancelBooking(Long id) {
        Booking booking =
                bookingRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Booking not found with id : " + id));

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Booking is already cancelled");
        }

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Completed booking cannot be cancelled");
        }

        booking.setStatus("CANCELLED");
        Booking updatedBooking = bookingRepository.save(booking);

        // Free vehicle back to AVAILABLE via Feign Client (protected by Resilience4j Circuit Breaker)
        vehicleClient.updateVehicleStatus(booking.getVehicleId(), "AVAILABLE");

        return convertToResponse(updatedBooking);
    }

    @Override
    public BookingResponse returnVehicle(Long id) {
        Booking booking =
                bookingRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Booking not found with id : " + id));

        if ("COMPLETED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Vehicle has already been returned for this booking");
        }

        if ("CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new BookingException("Cancelled booking cannot be returned");
        }

        booking.setStatus("COMPLETED");
        Booking updatedBooking = bookingRepository.save(booking);

        // Mark vehicle back to AVAILABLE via Feign Client (protected by Resilience4j Circuit Breaker)
        vehicleClient.updateVehicleStatus(booking.getVehicleId(), "AVAILABLE");

        return convertToResponse(updatedBooking);
    }

    private BookingResponse convertToResponse(
            Booking booking) {

        BookingResponse response =
                new BookingResponse();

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