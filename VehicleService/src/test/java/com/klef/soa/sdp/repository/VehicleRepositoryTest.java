package com.klef.soa.sdp.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.entity.Vehicle;

@SpringBootTest
@Transactional
@DisplayName("Vehicle Repository Integration Tests (JUnit 5 + AssertJ)")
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

        assertThat(saved.getId()).isNotNull();
        Optional<Vehicle> found = vehicleRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getVehicleNumber()).isEqualTo("TS-09-EA-1001");
        assertThat(found.get().getStatus()).isEqualTo("AVAILABLE");
        assertThat(found.get().getPricePerDay()).isEqualTo(120.0);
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
        assertThat(availableVehicles).extracting(Vehicle::getVehicleNumber).contains("TS-09-EA-1002");

        List<Vehicle> maintenanceVehicles = vehicleRepository.findByStatus("MAINTENANCE");
        assertThat(maintenanceVehicles).extracting(Vehicle::getVehicleNumber).contains("TS-09-EA-1003");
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
        assertThat(suvs).extracting(Vehicle::getVehicleNumber).contains("TS-09-EA-1004");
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
        assertThat(evs).extracting(Vehicle::getVehicleNumber).contains("TS-09-EA-1005");
    }
}
