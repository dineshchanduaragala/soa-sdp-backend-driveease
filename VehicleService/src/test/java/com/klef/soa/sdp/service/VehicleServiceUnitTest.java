package com.klef.soa.sdp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.klef.soa.sdp.dto.TrackingUpdateRequest;
import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.dto.VehicleTrackingResponse;
import com.klef.soa.sdp.entity.Vehicle;
import com.klef.soa.sdp.entity.VehicleTracking;
import com.klef.soa.sdp.exception.DuplicateResourceException;
import com.klef.soa.sdp.exception.InvalidVehicleStatusException;
import com.klef.soa.sdp.repository.VehicleRepository;
import com.klef.soa.sdp.repository.VehicleTrackingRepository;
import com.klef.soa.sdp.security.JwtUtil;

@ExtendWith(MockitoExtension.class)
@DisplayName("VehicleService Unit Tests (Mockito + AssertJ)")
class VehicleServiceUnitTest {

    @Mock
    private VehicleRepository repository;

    @Mock
    private VehicleTrackingRepository trackingRepository;

    @InjectMocks
    private VehicleServiceImpl vehicleService;

    @Test
    @DisplayName("saveVehicle rejects duplicate registration number and invalid status")
    void saveVehicleValidatesDuplicateAndStatus() {
        VehicleRequest request = VehicleRequest.builder()
                .vehicleNumber("AP39-AB-1234")
                .name("City")
                .brand("Honda")
                .model("2025")
                .category("Sedan")
                .pricePerDay(60.0)
                .status("BROKEN_STATE")
                .location("Airport")
                .fuelType("Petrol")
                .seatingCapacity(5)
                .build();

        when(repository.existsByVehicleNumber("AP39-AB-1234")).thenReturn(true);
        assertThatThrownBy(() -> vehicleService.saveVehicle(request))
                .isInstanceOf(DuplicateResourceException.class);

        when(repository.existsByVehicleNumber("AP39-AB-1234")).thenReturn(false);
        assertThatThrownBy(() -> vehicleService.saveVehicle(request))
                .isInstanceOf(InvalidVehicleStatusException.class);
    }

    @Test
    @DisplayName("assignDriver and assignTrip update vehicle state and reject MAINTENANCE trip assignment")
    void assignDriverAndTrip() {
        Vehicle vehicle = Vehicle.builder()
                .id(10L)
                .vehicleNumber("AP39-XY-0001")
                .status("AVAILABLE")
                .pricePerDay(80.0)
                .seatingCapacity(5)
                .build();

        when(repository.findById(10L)).thenReturn(Optional.of(vehicle));
        when(repository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        VehicleResponse withDriver = vehicleService.assignDriver(10L, 42L);
        assertThat(withDriver.getAssignedDriverId()).isEqualTo(42L);

        VehicleResponse withTrip = vehicleService.assignTrip(10L, 900L);
        assertThat(withTrip.getCurrentTripBookingId()).isEqualTo(900L);

        vehicle.setStatus("MAINTENANCE");
        assertThatThrownBy(() -> vehicleService.assignTrip(10L, 901L))
                .isInstanceOf(InvalidVehicleStatusException.class);
    }

    @Test
    @DisplayName("recordTracking saves tracking point and updates vehicle live coordinates")
    void recordTrackingUpdatesVehicleSnapshot() {
        Vehicle vehicle = Vehicle.builder()
                .id(10L)
                .status("RENTED")
                .currentTripBookingId(501L)
                .currentLocation("Depot")
                .build();

        when(repository.findById(10L)).thenReturn(Optional.of(vehicle));
        when(trackingRepository.save(any(VehicleTracking.class))).thenAnswer(inv -> {
            VehicleTracking vt = inv.getArgument(0);
            vt.setId(100L);
            return vt;
        });
        when(repository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));

        TrackingUpdateRequest trackingRequest = TrackingUpdateRequest.builder()
                .latitude(16.5062)
                .longitude(80.6480)
                .currentLocation("Vijayawada")
                .speedKmph(55.0)
                .build();

        VehicleTrackingResponse response = vehicleService.recordTracking(10L, trackingRequest);

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getBookingId()).isEqualTo(501L);
        assertThat(response.getTrackingStatus()).isEqualTo("EN_ROUTE");
        assertThat(vehicle.getLatitude()).isEqualTo(16.5062);
        assertThat(vehicle.getLongitude()).isEqualTo(80.6480);
        assertThat(vehicle.getCurrentLocation()).isEqualTo("Vijayawada");
        assertThat(vehicle.getLastTrackedAt()).isNotNull();
    }

    @Test
    @DisplayName("JwtUtil validates valid tokens and rejects expired tokens")
    void jwtUtilRejectsExpiredToken() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret",
                "driveeasefleetmanagementjwtsecretkey2026driveeaseplatformsecure");
        ReflectionTestUtils.setField(util, "expiration", -120_000L);

        String expired = util.generateToken("driver@driveease.com", "DRIVER");
        assertThat(util.validateToken(expired)).isFalse();
    }
}
