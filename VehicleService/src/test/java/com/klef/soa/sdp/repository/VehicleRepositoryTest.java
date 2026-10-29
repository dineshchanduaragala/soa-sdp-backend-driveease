package com.klef.soa.sdp.repository;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.Vehicle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@DisplayName("Vehicle Repository Tests (JUnit 5 - No Mockito)")
public class VehicleRepositoryTest {

    @Autowired
    private VehicleRepository vehicleRepository;

    @Test
    @DisplayName("Should save a new vehicle and retrieve by ID")
    void testSaveAndFindById() {
        Vehicle vehicle = Vehicle.builder()
                .vehicleNumber("TS-09-EA-1001")
                .name("Model S")
                .brand("Tesla")
                .model("2025")
                .category("Electric")
                .pricePerDay(120.0)
                .status("AVAILABLE")
                .location("Airport Hub")
                .fuelType("Electric")
                .seatingCapacity(5)
                .build();

        Vehicle saved = vehicleRepository.save(vehicle);

        assertNotNull(saved.getId(), "Generated vehicle ID should not be null");
        Optional<Vehicle> found = vehicleRepository.findById(saved.getId());
        assertTrue(found.isPresent(), "Vehicle should be found by ID");
        assertEquals("TS-09-EA-1001", found.get().getVehicleNumber());
        assertEquals("AVAILABLE", found.get().getStatus());
        assertEquals(120.0, found.get().getPricePerDay());
    }

    @Test
    @DisplayName("Should find vehicles by status")
    void testFindByStatus() {
        Vehicle v1 = Vehicle.builder()
                .vehicleNumber("TS-09-EA-1002")
                .name("Corolla")
                .brand("Toyota")
                .model("2024")
                .category("Sedan")
                .pricePerDay(50.0)
                .status("AVAILABLE")
                .location("Downtown")
                .fuelType("Petrol")
                .seatingCapacity(5)
                .build();

        Vehicle v2 = Vehicle.builder()
                .vehicleNumber("TS-09-EA-1003")
                .name("Civic")
                .brand("Honda")
                .model("2023")
                .category("Sedan")
                .pricePerDay(55.0)
                .status("MAINTENANCE")
                .location("Downtown Service Bay")
                .fuelType("Petrol")
                .seatingCapacity(5)
                .build();

        vehicleRepository.save(v1);
        vehicleRepository.save(v2);

        List<Vehicle> availableVehicles = vehicleRepository.findByStatus("AVAILABLE");
        assertFalse(availableVehicles.isEmpty(), "Available vehicles list should not be empty");
        assertTrue(availableVehicles.stream().anyMatch(v -> "TS-09-EA-1002".equals(v.getVehicleNumber())));

        List<Vehicle> maintenanceVehicles = vehicleRepository.findByStatus("MAINTENANCE");
        assertTrue(maintenanceVehicles.stream().anyMatch(v -> "TS-09-EA-1003".equals(v.getVehicleNumber())));
    }

    @Test
    @DisplayName("Should find vehicles by category")
    void testFindByCategory() {
        Vehicle suv = Vehicle.builder()
                .vehicleNumber("TS-09-EA-1004")
                .name("X5")
                .brand("BMW")
                .model("2024")
                .category("SUV")
                .pricePerDay(150.0)
                .status("AVAILABLE")
                .location("Airport Hub")
                .fuelType("Diesel")
                .seatingCapacity(7)
                .build();

        vehicleRepository.save(suv);

        List<Vehicle> suvs = vehicleRepository.findByCategory("SUV");
        assertFalse(suvs.isEmpty(), "SUV list should not be empty");
        assertTrue(suvs.stream().anyMatch(v -> "TS-09-EA-1004".equals(v.getVehicleNumber())));
    }

    @Test
    @DisplayName("Should find vehicles by fuel type")
    void testFindByFuelType() {
        Vehicle ev = Vehicle.builder()
                .vehicleNumber("TS-09-EA-1005")
                .name("Ioniq 5")
                .brand("Hyundai")
                .model("2025")
                .category("Electric")
                .pricePerDay(95.0)
                .status("AVAILABLE")
                .location("Suburbs")
                .fuelType("Electric")
                .seatingCapacity(5)
                .build();

        vehicleRepository.save(ev);

        List<Vehicle> evs = vehicleRepository.findByFuelType("Electric");
        assertFalse(evs.isEmpty(), "Electric vehicles list should not be empty");
        assertTrue(evs.stream().anyMatch(v -> "TS-09-EA-1005".equals(v.getVehicleNumber())));
    }
}

