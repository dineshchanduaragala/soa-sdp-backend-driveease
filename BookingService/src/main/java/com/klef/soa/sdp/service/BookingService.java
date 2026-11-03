package com.klef.soa.sdp.service;

import java.time.LocalDate;
import java.util.List;

import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.BookingResponse;

public interface BookingService {

    BookingResponse saveBooking(BookingRequest request, Long requesterUserId, boolean administrator);

    List<BookingResponse> getAllBookings();

    BookingResponse getBookingById(Long id, Long requesterUserId, boolean administrator);

    BookingResponse updateBooking(Long id, BookingRequest request, Long requesterUserId, boolean administrator);

    public String deleteBooking(Long id);

    List<BookingResponse> getAllBookingsByUserId(Long userId, Long requesterUserId, boolean administrator);

    List<BookingResponse> getAllBookingsByVehicleId(Long vehicleId);

    List<BookingResponse> getAllBookingsByStatus(String status);

    boolean checkAvailability(Long vehicleId, LocalDate startDate, LocalDate endDate);

    BookingResponse cancelBooking(Long id, Long requesterUserId, boolean administrator);

    BookingResponse returnVehicle(Long id, Long requesterUserId, boolean administrator);

    void reconcileVehicleStatuses();
}
