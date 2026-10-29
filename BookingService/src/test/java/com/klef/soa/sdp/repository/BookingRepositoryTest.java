package com.klef.soa.sdp.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.Booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@DisplayName("Booking Repository Tests (JUnit 5 - No Mockito)")
public class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    @DisplayName("Should save a booking and retrieve it by ID")
    void testSaveAndFindById() {
        Booking booking = Booking.builder()
                .userId(101L)
                .vehicleId(201L)
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 5))
                .status("CONFIRMED")
                .totalAmount(400.0)
                .build();

        Booking saved = bookingRepository.save(booking);

        assertNotNull(saved.getId(), "Booking ID should be generated");
        Optional<Booking> found = bookingRepository.findById(saved.getId());
        assertTrue(found.isPresent(), "Booking should be present in database");
        assertEquals(101L, found.get().getUserId());
        assertEquals(201L, found.get().getVehicleId());
        assertEquals("CONFIRMED", found.get().getStatus());
        assertEquals(400.0, found.get().getTotalAmount());
    }

    @Test
    @DisplayName("Should find bookings by user ID")
    void testFindByUserId() {
        Booking booking = Booking.builder()
                .userId(102L)
                .vehicleId(202L)
                .startDate(LocalDate.of(2026, 11, 10))
                .endDate(LocalDate.of(2026, 11, 12))
                .status("CONFIRMED")
                .totalAmount(200.0)
                .build();
        bookingRepository.save(booking);

        List<Booking> userBookings = bookingRepository.findByUserId(102L);
        assertFalse(userBookings.isEmpty(), "Bookings for user 102 should exist");
        assertTrue(userBookings.stream().anyMatch(b -> b.getVehicleId().equals(202L)));
    }

    @Test
    @DisplayName("Should find bookings by vehicle ID")
    void testFindByVehicleId() {
        Booking booking = Booking.builder()
                .userId(103L)
                .vehicleId(203L)
                .startDate(LocalDate.of(2026, 11, 15))
                .endDate(LocalDate.of(2026, 11, 18))
                .status("CONFIRMED")
                .totalAmount(300.0)
                .build();
        bookingRepository.save(booking);

        List<Booking> vehicleBookings = bookingRepository.findByVehicleId(203L);
        assertFalse(vehicleBookings.isEmpty(), "Bookings for vehicle 203 should exist");
        assertTrue(vehicleBookings.stream().anyMatch(b -> b.getUserId().equals(103L)));
    }

    @Test
    @DisplayName("Should find bookings by status")
    void testFindByStatus() {
        Booking b1 = Booking.builder()
                .userId(104L)
                .vehicleId(204L)
                .startDate(LocalDate.of(2026, 11, 20))
                .endDate(LocalDate.of(2026, 11, 22))
                .status("COMPLETED")
                .totalAmount(180.0)
                .build();
        bookingRepository.save(b1);

        List<Booking> completed = bookingRepository.findByStatus("COMPLETED");
        assertFalse(completed.isEmpty(), "Completed bookings should exist");
        assertTrue(completed.stream().anyMatch(b -> b.getUserId().equals(104L)));
    }

    @Test
    @DisplayName("Should detect overlapping bookings using temporal interval check")
    void testDateOverlapQuery_DetectsOverlap() {
        Long vehicleId = 999L;
        // Existing reservation: Nov 10 to Nov 15
        Booking existing = Booking.builder()
                .userId(105L)
                .vehicleId(vehicleId)
                .startDate(LocalDate.of(2026, 11, 10))
                .endDate(LocalDate.of(2026, 11, 15))
                .status("CONFIRMED")
                .totalAmount(500.0)
                .build();
        bookingRepository.save(existing);

        // Case A: Requested Nov 12 to Nov 18 (Overlaps tail of existing booking)
        // Spring Data JPA Query signature: findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(vehicleId, requestedEndDate, requestedStartDate)
        List<Booking> overlap1 = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId,
                LocalDate.of(2026, 11, 18),
                LocalDate.of(2026, 11, 12)
        );
        assertEquals(1, overlap1.size(), "Should detect overlap when requested booking starts before existing ends");

        // Case B: Requested Nov 08 to Nov 12 (Overlaps head of existing booking)
        List<Booking> overlap2 = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId,
                LocalDate.of(2026, 11, 12),
                LocalDate.of(2026, 11, 8)
        );
        assertEquals(1, overlap2.size(), "Should detect overlap when requested booking ends after existing starts");

        // Case C: Adjacent booking Nov 15 to Nov 20 (No overlap: start date == existing end date)
        List<Booking> adjacentAfter = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId,
                LocalDate.of(2026, 11, 20),
                LocalDate.of(2026, 11, 15)
        );
        assertEquals(0, adjacentAfter.size(), "Adjacent booking starting exactly on end date should not overlap");

        // Case D: Completely outside interval Nov 01 to Nov 05
        List<Booking> outsideBefore = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId,
                LocalDate.of(2026, 11, 5),
                LocalDate.of(2026, 11, 1)
        );
        assertEquals(0, outsideBefore.size(), "Completely prior booking should not overlap");
    }
}

