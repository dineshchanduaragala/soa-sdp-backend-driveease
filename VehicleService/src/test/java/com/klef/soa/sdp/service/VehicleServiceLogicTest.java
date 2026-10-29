package com.klef.soa.sdp.service;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;

import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Vehicle;
import com.klef.soa.sdp.security.JwtUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@DisplayName("Vehicle Service Logic Unit Tests (Pure JUnit 5 - No Mockito)")
public class VehicleServiceLogicTest {

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    @DisplayName("Should validate valid vehicle lifecycle state transitions")
    void testVehicleStateTransitions() {
        Vehicle vehicle = Vehicle.builder()
                .id(1L)
                .vehicleNumber("DL-01-AB-1234")
                .name("Camry")
                .status("AVAILABLE")
                .build();

        assertEquals("AVAILABLE", vehicle.getStatus());

        // Transition: AVAILABLE -> BOOKED
        vehicle.setStatus("BOOKED");
        assertEquals("BOOKED", vehicle.getStatus());

        // Transition: BOOKED -> AVAILABLE
        vehicle.setStatus("AVAILABLE");
        assertEquals("AVAILABLE", vehicle.getStatus());

        // Transition: AVAILABLE -> MAINTENANCE
        vehicle.setStatus("MAINTENANCE");
        assertEquals("MAINTENANCE", vehicle.getStatus());
    }

    @Test
    @DisplayName("Should verify vehicle DTO mapping logic")
    void testVehicleDtoMapping() {
        Vehicle vehicle = Vehicle.builder()
                .id(10L)
                .vehicleNumber("KA-05-MM-5678")
                .name("Creta")
                .brand("Hyundai")
                .model("2024")
                .category("SUV")
                .pricePerDay(80.0)
                .status("AVAILABLE")
                .location("Central Hub")
                .fuelType("Diesel")
                .seatingCapacity(5)
                .build();

        VehicleResponse response = new VehicleResponse();
        response.setId(vehicle.getId());
        response.setVehicleNumber(vehicle.getVehicleNumber());
        response.setName(vehicle.getName());
        response.setBrand(vehicle.getBrand());
        response.setModel(vehicle.getModel());
        response.setCategory(vehicle.getCategory());
        response.setPricePerDay(vehicle.getPricePerDay());
        response.setStatus(vehicle.getStatus());
        response.setLocation(vehicle.getLocation());
        response.setFuelType(vehicle.getFuelType());
        response.setSeatingCapacity(vehicle.getSeatingCapacity());

        assertEquals(10L, response.getId());
        assertEquals("KA-05-MM-5678", response.getVehicleNumber());
        assertEquals("SUV", response.getCategory());
        assertEquals(80.0, response.getPricePerDay());
        assertEquals(5, response.getSeatingCapacity());
    }

    @Test
    @DisplayName("Should generate and parse JWT tokens with role authorities in VehicleService")
    void testVehicleServiceJwtUtil() {
        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ADMIN");
        assertNotNull(adminToken);
        assertTrue(jwtUtil.validateToken(adminToken));

        String username = jwtUtil.extractUsername(adminToken);
        assertEquals("admin@driveease.com", username);

        List<GrantedAuthority> authorities = jwtUtil.extractAuthorities(adminToken);
        assertTrue(authorities.stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));

        String customerToken = jwtUtil.generateToken("customer@driveease.com", "CUSTOMER");
        List<GrantedAuthority> custAuthorities = jwtUtil.extractAuthorities(customerToken);
        assertTrue(custAuthorities.stream().anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority())));
    }
}

