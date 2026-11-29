package com.klef.soa.sdp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import com.klef.soa.sdp.client.UserClient;
import com.klef.soa.sdp.client.VehicleClient;
import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.BookingResponse;
import com.klef.soa.sdp.dto.TripCostResponse;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.repository.BookingRepository;
import com.klef.soa.sdp.security.JwtUtil;

@ExtendWith(MockitoExtension.class)
@DisplayName("BookingService Unit Tests (Mockito + AssertJ)")
class BookingServiceUnitTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private VehicleClient vehicleClient;

    @Mock
    private UserClient userClient;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private BookingServiceImpl bookingService;

    @Test
    @DisplayName("calculateTripCost computes base rental, distance charge, and extra passenger surcharge")
    void calculateTripCostBreakdown() {
        VehicleResponse vehicle = VehicleResponse.builder()
                .id(1L)
                .status("AVAILABLE")
                .pricePerDay(100.0)
                .pricePerKm(15.0)
                .seatingCapacity(10)
                .build();
        when(vehicleClient.getVehicleById(1L)).thenReturn(vehicle);

        TripCostResponse cost = bookingService.calculateTripCost(
                1L, "Vijayawada", "Hyderabad",
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(5),
                5, 200.0);

        assertThat(cost.getDays()).isEqualTo(3);
        assertThat(cost.getBaseRentalCost()).isEqualTo(300.0);
        assertThat(cost.getDistanceCost()).isEqualTo(3000.0);
        assertThat(cost.getPassengerSurcharge()).isEqualTo(300.0);
        assertThat(cost.getTotalCost()).isEqualTo(3600.0);
    }

    @Test
    @DisplayName("saveBooking rejects passenger count exceeding vehicle seating capacity")
    void saveBookingRejectsExcessPassengers() {
        UserResponse user = UserResponse.builder().id(10L).email("c@driveease.com").build();
        VehicleResponse vehicle = VehicleResponse.builder()
                .id(1L).status("AVAILABLE").pricePerDay(75.0).seatingCapacity(4).build();

        when(jwtUtil.generateToken("booking-service", "SERVICE")).thenReturn("svc-jwt");
        when(userClient.getUserById(any(), eq(10L))).thenReturn(user);
        when(vehicleClient.getVehicleById(1L)).thenReturn(vehicle);

        BookingRequest request = new BookingRequest(
                null, 1L, "A", "B", 6, 40.0,
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(3));

        assertThatThrownBy(() -> bookingService.saveBooking(request, 10L, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("seating capacity");
    }

    @Test
    @DisplayName("startTrip requires assigned driver, activates booking, and assigns trip to vehicle")
    void startTripSyncsDriverAndVehicle() {
        Booking confirmed = Booking.builder()
                .id(55L)
                .userId(10L)
                .vehicleId(3L)
                .status("CONFIRMED")
                .startDate(LocalDate.now().plusDays(1))
                .endDate(LocalDate.now().plusDays(2))
                .totalAmount(100.0)
                .build();

        VehicleResponse noDriver = VehicleResponse.builder().id(3L).status("BOOKED").build();
        when(bookingRepository.findById(55L)).thenReturn(Optional.of(confirmed));
        when(vehicleClient.getVehicleById(3L)).thenReturn(noDriver);

        assertThatThrownBy(() -> bookingService.startTrip(55L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("driver");

        VehicleResponse withDriver = VehicleResponse.builder()
                .id(3L).status("BOOKED").assignedDriverId(99L).build();
        when(jwtUtil.generateToken("booking-service", "SERVICE")).thenReturn("svc-jwt");
        when(vehicleClient.getVehicleById(3L)).thenReturn(withDriver);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.findByVehicleIdAndStatusIn(any(), any())).thenReturn(List.of(confirmed));

        BookingResponse started = bookingService.startTrip(55L);

        assertThat(started.getStatus()).isEqualTo("ACTIVE");
        assertThat(started.getAssignedDriverId()).isEqualTo(99L);
        verify(vehicleClient).assignTrip("Bearer svc-jwt", 3L, 55L);
        verify(vehicleClient).updateVehicleStatus("Bearer svc-jwt", 3L, "RENTED");
    }

    @Test
    @DisplayName("deleteBooking blocks CONFIRMED bookings")
    void deleteBookingBlocksConfirmed() {
        Booking confirmed = Booking.builder().id(12L).vehicleId(3L).status("CONFIRMED").build();
        when(bookingRepository.findById(12L)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> bookingService.deleteBooking(12L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("JwtUtil rejects expired token")
    void jwtUtilRejectsExpiredToken() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret",
                "driveeasefleetmanagementjwtsecretkey2026driveeaseplatformsecure");
        ReflectionTestUtils.setField(util, "expiration", -120_000L);

        String expired = util.generateToken("user@driveease.com", "CUSTOMER", 10L);
        assertThat(util.validateToken(expired)).isFalse();
    }
}
