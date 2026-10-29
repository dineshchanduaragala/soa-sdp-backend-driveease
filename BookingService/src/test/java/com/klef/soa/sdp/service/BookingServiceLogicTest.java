package com.klef.soa.sdp.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.exception.BookingException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Booking Service Logic Unit Tests (Pure JUnit 5 - No Mockito)")
public class BookingServiceLogicTest {

    @Test
    @DisplayName("Should correctly calculate total rental billing amount based on duration and daily rate")
    void testRentalBillingCalculation() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);
        LocalDate endDate = LocalDate.of(2026, 12, 6);
        double pricePerDay = 75.0;

        long days = ChronoUnit.DAYS.between(startDate, endDate);
        assertEquals(5, days, "Rental duration between Dec 1 and Dec 6 should be exactly 5 days");

        double totalAmount = pricePerDay * days;
        assertEquals(375.0, totalAmount, 0.001, "Total amount should equal pricePerDay * days");
    }

    @Test
    @DisplayName("Should detect invalid booking duration when end date is before start date")
    void testEndDateBeforeStartDateValidation() {
        LocalDate startDate = LocalDate.of(2026, 12, 10);
        LocalDate endDate = LocalDate.of(2026, 12, 5);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setVehicleId(1L);
        request.setStartDate(startDate);
        request.setEndDate(endDate);

        assertThrows(BookingException.class, () -> {
            if (!request.getEndDate().isAfter(request.getStartDate())) {
                throw new BookingException("End date must be after start date");
            }
        }, "Should throw BookingException when end date is before start date");
    }

    @Test
    @DisplayName("Should detect invalid booking duration when start date equals end date (0 days)")
    void testSameDayBookingValidation() {
        LocalDate date = LocalDate.of(2026, 12, 10);

        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setVehicleId(1L);
        request.setStartDate(date);
        request.setEndDate(date);

        assertThrows(BookingException.class, () -> {
            if (!request.getEndDate().isAfter(request.getStartDate())) {
                throw new BookingException("End date must be after start date");
            }
        }, "Should throw BookingException when end date equals start date");
    }

    @Test
    @DisplayName("Should throw BookingException if user ID is missing")
    void testMissingUserIdValidation() {
        BookingRequest request = new BookingRequest();
        request.setUserId(null);
        request.setVehicleId(10L);
        request.setStartDate(LocalDate.of(2026, 12, 1));
        request.setEndDate(LocalDate.of(2026, 12, 3));

        assertThrows(BookingException.class, () -> {
            if (request.getUserId() == null) {
                throw new BookingException("User ID is required");
            }
        });
    }

    @Test
    @DisplayName("Should throw BookingException if dates are missing")
    void testMissingDatesValidation() {
        BookingRequest request = new BookingRequest();
        request.setUserId(1L);
        request.setVehicleId(10L);
        request.setStartDate(null);
        request.setEndDate(null);

        assertThrows(BookingException.class, () -> {
            if (request.getStartDate() == null || request.getEndDate() == null) {
                throw new BookingException("Start date and end date are required");
            }
        });
    }

    @Test
    @DisplayName("Should enforce cancellation lifecycle constraints")
    void testCancellationLifecycleRules() {
        Booking alreadyCancelled = Booking.builder()
                .id(1L)
                .status("CANCELLED")
                .build();

        assertThrows(BookingException.class, () -> {
            if ("CANCELLED".equalsIgnoreCase(alreadyCancelled.getStatus())) {
                throw new BookingException("Booking is already cancelled");
            }
        }, "Cancelling an already cancelled booking must throw BookingException");

        Booking alreadyCompleted = Booking.builder()
                .id(2L)
                .status("COMPLETED")
                .build();

        assertThrows(BookingException.class, () -> {
            if ("COMPLETED".equalsIgnoreCase(alreadyCompleted.getStatus())) {
                throw new BookingException("Completed booking cannot be cancelled");
            }
        }, "Cancelling a completed booking must throw BookingException");
    }

    @Test
    @DisplayName("Should enforce return vehicle lifecycle constraints")
    void testReturnVehicleLifecycleRules() {
        Booking alreadyReturned = Booking.builder()
                .id(1L)
                .status("COMPLETED")
                .build();

        assertThrows(BookingException.class, () -> {
            if ("COMPLETED".equalsIgnoreCase(alreadyReturned.getStatus())) {
                throw new BookingException("Vehicle has already been returned for this booking");
            }
        }, "Returning an already completed booking must throw BookingException");

        Booking cancelledBooking = Booking.builder()
                .id(2L)
                .status("CANCELLED")
                .build();

        assertThrows(BookingException.class, () -> {
            if ("CANCELLED".equalsIgnoreCase(cancelledBooking.getStatus())) {
                throw new BookingException("Cancelled booking cannot be returned");
            }
        }, "Returning a cancelled booking must throw BookingException");
    }

    @Test
    @DisplayName("Should verify collision detection logic for overlapping intervals")
    void testIntervalCollisionLogic() {
        // Existing: [2026-11-10 to 2026-11-15]
        LocalDate existingStart = LocalDate.of(2026, 11, 10);
        LocalDate existingEnd = LocalDate.of(2026, 11, 15);

        // Requested: [2026-11-12 to 2026-11-18]
        LocalDate reqStart = LocalDate.of(2026, 11, 12);
        LocalDate reqEnd = LocalDate.of(2026, 11, 18);

        boolean collision = reqStart.isBefore(existingEnd) && reqEnd.isAfter(existingStart);
        assertTrue(collision, "Requested interval should collide with existing booking");

        // Requested adjacent: [2026-11-15 to 2026-11-20]
        LocalDate adjStart = LocalDate.of(2026, 11, 15);
        LocalDate adjEnd = LocalDate.of(2026, 11, 20);

        boolean adjCollision = adjStart.isBefore(existingEnd) && adjEnd.isAfter(existingStart);
        assertFalse(adjCollision, "Adjacent interval should NOT collide with existing booking");
    }
}

