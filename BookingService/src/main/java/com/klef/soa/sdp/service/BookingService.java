package com.klef.soa.sdp.service;

import java.time.LocalDate;
import java.util.List;

import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.BookingResponse;

public interface BookingService {

    BookingResponse saveBooking(BookingRequest request);

    List<BookingResponse> getAllBookings();

    BookingResponse getBookingById(Long id);

    BookingResponse updateBooking(Long id, BookingRequest request);

    public String deleteBooking(Long id);

    List<BookingResponse> getAllBookingsByUserId(Long userId);

    List<BookingResponse> getAllBookingsByVehicleId(Long vehicleId);

    List<BookingResponse> getAllBookingsByStatus(String status);

    boolean checkAvailability(Long vehicleId, LocalDate startDate, LocalDate endDate);

    BookingResponse cancelBooking(Long id);

    BookingResponse returnVehicle(Long id);
}

