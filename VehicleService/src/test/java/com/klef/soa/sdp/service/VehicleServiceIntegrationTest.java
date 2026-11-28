package com.klef.soa.sdp.service;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.exception.DuplicateResourceException;
import com.klef.soa.sdp.exception.InvalidVehicleStatusException;
import com.klef.soa.sdp.repository.VehicleRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
@DisplayName("Vehicle Service Integration Tests (JUnit 5)")
class VehicleServiceIntegrationTest {

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Test
    @DisplayName("Saving a vehicle persists its details and defaults status to available")
    void saveVehiclePersistsDetailsAndDefaultStatus() {
        VehicleRequest request = vehicleRequest(null);

        var response = vehicleService.saveVehicle(request);
        var savedVehicle = vehicleRepository.findById(response.getId()).orElseThrow();

        assertEquals(request.getVehicleNumber(), savedVehicle.getVehicleNumber());
        assertEquals("AVAILABLE", savedVehicle.getStatus());
        assertEquals(request.getVehicleNumber(), response.getVehicleNumber());
    }

    @Test
    @DisplayName("Status updates persist and update availability")
    void statusUpdatePersistsAndChangesAvailability() {
        var created = vehicleService.saveVehicle(vehicleRequest(null));

        var updated = vehicleService.updateVehicleStatus(created.getId(), "MAINTENANCE");

        assertEquals("MAINTENANCE", updated.getStatus());
        assertEquals("MAINTENANCE",
                vehicleRepository.findById(created.getId()).orElseThrow().getStatus());
        org.junit.jupiter.api.Assertions.assertFalse(vehicleService.checkAvailability(created.getId()));
    }

    @Test
    @DisplayName("Unsupported status is rejected by the vehicle service")
    void invalidStatusIsRejected() {
        var created = vehicleService.saveVehicle(vehicleRequest(null));

        assertThrows(InvalidVehicleStatusException.class,
                () -> vehicleService.updateVehicleStatus(created.getId(), "UNKNOWN"));
        assertEquals("AVAILABLE",
                vehicleRepository.findById(created.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Unsupported status on vehicle creation and duplicate plate number are rejected")
    void invalidStatusOnCreateAndDuplicateVehicleNumberAreRejected() {
        VehicleRequest invalidStatus = vehicleRequest("NOT_A_STATUS");
        assertThrows(InvalidVehicleStatusException.class,
                () -> vehicleService.saveVehicle(invalidStatus));

        VehicleRequest valid = vehicleRequest(null);
        vehicleService.saveVehicle(valid);
        assertThrows(DuplicateResourceException.class,
                () -> vehicleService.saveVehicle(valid));
    }

    private VehicleRequest vehicleRequest(String status) {
        return VehicleRequest.builder()
                .vehicleNumber("TEST-" + UUID.randomUUID())
                .name("Integration Test Vehicle")
                .brand("Test Brand")
                .model("Test Model")
                .category("Sedan")
                .pricePerDay(75.0)
                .status(status)
                .location("Test Hub")
                .fuelType("Hybrid")
                .seatingCapacity(5)
                .build();
    }
}
