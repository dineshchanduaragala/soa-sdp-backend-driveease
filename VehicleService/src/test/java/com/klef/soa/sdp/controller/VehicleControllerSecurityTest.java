package com.klef.soa.sdp.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.klef.soa.sdp.entity.Vehicle;
import com.klef.soa.sdp.repository.VehicleRepository;
import com.klef.soa.sdp.security.JwtUtil;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
@DisplayName("Vehicle Controller & Security Integration Tests (JUnit 5 + MockMvc)")
public class VehicleControllerSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private VehicleRepository vehicleRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Public Endpoint: GET /vehicle/ should be accessible without authentication")
    void testPublicHomeEndpoint() throws Exception {
        mockMvc.perform(get("/vehicle/"))
                .andExpect(status().isOk())
                .andExpect(content().string("DriveEase Vehicle Service is Running...!!!"));
    }

    @Test
    @DisplayName("Public Endpoint: GET /vehicle/displayall should be accessible without authentication")
    void testPublicDisplayAllEndpoint() throws Exception {
        mockMvc.perform(get("/vehicle/displayall"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Public Endpoint: GET /vehicle/available should be accessible without authentication")
    void testPublicAvailableEndpoint() throws Exception {
        mockMvc.perform(get("/vehicle/available"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Security: Protected POST /vehicle/add should return 401 Unauthorized without token")
    void testAddVehicle_WithoutToken_ReturnsUnauthorized() throws Exception {
        String payload = """
                {
                    "vehicleNumber": "MH-02-ZZ-9999",
                    "name": "Nexon EV",
                    "brand": "Tata",
                    "model": "2025",
                    "category": "Electric",
                    "pricePerDay": 65.0,
                    "status": "AVAILABLE",
                    "location": "Airport",
                    "fuelType": "Electric",
                    "seatingCapacity": 5
                }
                """;

        mockMvc.perform(post("/vehicle/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Security: Protected POST /vehicle/add with CUSTOMER token should return 403 Forbidden")
    void testAddVehicle_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        String payload = """
                {
                    "vehicleNumber": "MH-02-ZZ-9998",
                    "name": "Nexon EV",
                    "brand": "Tata",
                    "model": "2025",
                    "category": "Electric",
                    "pricePerDay": 65.0,
                    "status": "AVAILABLE",
                    "location": "Airport",
                    "fuelType": "Electric",
                    "seatingCapacity": 5
                }
                """;

        mockMvc.perform(post("/vehicle/add")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("Security: Protected POST /vehicle/add with ADMIN token should succeed with 201 Created")
    void testAddVehicle_WithAdminToken_Succeeds() throws Exception {
        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ROLE_ADMIN");

        String payload = """
                {
                    "vehicleNumber": "MH-02-ZZ-9997",
                    "name": "Harrier",
                    "brand": "Tata",
                    "model": "2025",
                    "category": "SUV",
                    "pricePerDay": 110.0,
                    "status": "AVAILABLE",
                    "location": "Airport Hub",
                    "fuelType": "Diesel",
                    "seatingCapacity": 5
                }
                """;

        mockMvc.perform(post("/vehicle/add")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleNumber").value("MH-02-ZZ-9997"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("Security: Protected DELETE /vehicle/delete/{id} with CUSTOMER token should return 403 Forbidden")
    void testDeleteVehicle_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        mockMvc.perform(delete("/vehicle/delete/1")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Vehicle status changes require an administrator or trusted service token")
    void testUpdateVehicleStatus_RejectsUnauthenticatedAndCustomerRequests() throws Exception {
        mockMvc.perform(put("/vehicle/updatestatus/1").param("status", "BOOKED"))
                .andExpect(status().isUnauthorized());

        String customerToken = jwtUtil.generateToken("customer@driveease.com", "CUSTOMER");
        mockMvc.perform(put("/vehicle/updatestatus/1")
                        .header("Authorization", "Bearer " + customerToken)
                        .param("status", "BOOKED"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Booking Service token can update status; unsupported statuses are rejected")
    void testUpdateVehicleStatus_AuthorizedServiceAndStatusValidation() throws Exception {
        Vehicle vehicle = Vehicle.builder()
                .vehicleNumber("TEST-" + UUID.randomUUID())
                .name("Test vehicle")
                .brand("Test")
                .model("Model")
                .category("Sedan")
                .pricePerDay(50.0)
                .status("AVAILABLE")
                .location("Test hub")
                .fuelType("Hybrid")
                .seatingCapacity(5)
                .build();
        Vehicle saved = vehicleRepository.saveAndFlush(vehicle);
        String serviceToken = jwtUtil.generateToken("booking-service", "SERVICE");

        mockMvc.perform(put("/vehicle/updatestatus/" + saved.getId())
                        .header("Authorization", "Bearer " + serviceToken)
                        .param("status", "BOOKED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"));

        mockMvc.perform(put("/vehicle/updatestatus/" + saved.getId())
                        .header("Authorization", "Bearer " + serviceToken)
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Driver assignment, trip assignment, and live vehicle tracking endpoints work with role checks")
    void testDriverTripAndTrackingLifecycle() throws Exception {
        Vehicle vehicle = Vehicle.builder()
                .vehicleNumber("TRK-" + UUID.randomUUID())
                .name("Innova Hycross")
                .brand("Toyota")
                .model("2025")
                .category("SUV")
                .pricePerDay(90.0)
                .pricePerKm(15.0)
                .status("AVAILABLE")
                .location("Airport Hub")
                .fuelType("Hybrid")
                .seatingCapacity(7)
                .build();
        Vehicle saved = vehicleRepository.saveAndFlush(vehicle);

        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ADMIN");
        String driverToken = jwtUtil.generateToken("driver@driveease.com", "DRIVER");
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "CUSTOMER");

        mockMvc.perform(put("/vehicle/" + saved.getId() + "/assign-driver")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"driverId\": 301}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriverId").value(301));

        mockMvc.perform(put("/vehicle/" + saved.getId() + "/assign-trip")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("bookingId", "501"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentTripBookingId").value(501));

        String trackingPayload = """
                {
                    "latitude": 16.5062,
                    "longitude": 80.6480,
                    "currentLocation": "Vijayawada NH-16",
                    "speedKmph": 62.5,
                    "trackingStatus": "EN_ROUTE"
                }
                """;

        mockMvc.perform(post("/vehicle/" + saved.getId() + "/tracking")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trackingPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/vehicle/" + saved.getId() + "/tracking")
                        .header("Authorization", "Bearer " + driverToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trackingPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(501))
                .andExpect(jsonPath("$.trackingStatus").value("EN_ROUTE"));

        mockMvc.perform(get("/vehicle/" + saved.getId() + "/tracking")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentLocation").value("Vijayawada NH-16"));

        mockMvc.perform(get("/vehicle/tracking/trip/501")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].vehicleId").value(saved.getId()));
    }
}
