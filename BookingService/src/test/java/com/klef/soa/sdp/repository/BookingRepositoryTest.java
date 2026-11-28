package com.klef.soa.sdp.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.Booking;

@SpringBootTest
@Transactional
@DisplayName("Booking Repository Integration Tests (JUnit 5 + AssertJ)")
public class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    @DisplayName("Should save a booking and retrieve it by ID")
    void testSaveAndFindById() {
        Booking booking = Booking.builder()
                .userId(101L)
                .vehicleId(201L)
                .source("Vijayawada")
                .destination("Guntur")
                .noOfPassengers(3)
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 5))
                .status("CONFIRMED")
                .totalAmount(400.0)
                .build();

        Booking saved = bookingRepository.save(booking);

        assertThat(saved.getId()).isNotNull();
        Optional<Booking> found = bookingRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getUserId()).isEqualTo(101L);
        assertThat(found.get().getVehicleId()).isEqualTo(201L);
        assertThat(found.get().getStatus()).isEqualTo("CONFIRMED");
        assertThat(found.get().getTotalAmount()).isEqualTo(400.0);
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
        assertThat(userBookings).isNotEmpty();
        assertThat(userBookings).extracting(Booking::getVehicleId).contains(202L);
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
        assertThat(vehicleBookings).isNotEmpty();
        assertThat(vehicleBookings).extracting(Booking::getUserId).contains(103L);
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
        assertThat(completed).isNotEmpty();
        assertThat(completed).extracting(Booking::getUserId).contains(104L);
    }

    @Test
    @DisplayName("Should detect overlapping bookings using temporal interval check")
    void testDateOverlapQuery_DetectsOverlap() {
        Long vehicleId = 999L;
        Booking existing = Booking.builder()
                .userId(105L)
                .vehicleId(vehicleId)
                .startDate(LocalDate.of(2026, 11, 10))
                .endDate(LocalDate.of(2026, 11, 15))
                .status("CONFIRMED")
                .totalAmount(500.0)
                .build();
        bookingRepository.save(existing);

        List<Booking> overlap1 = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId, LocalDate.of(2026, 11, 18), LocalDate.of(2026, 11, 12));
        assertThat(overlap1).hasSize(1);

        List<Booking> overlap2 = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId, LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 8));
        assertThat(overlap2).hasSize(1);

        List<Booking> adjacentAfter = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId, LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 15));
        assertThat(adjacentAfter).isEmpty();

        List<Booking> outsideBefore = bookingRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId, LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 1));
        assertThat(outsideBefore).isEmpty();
    }
}
