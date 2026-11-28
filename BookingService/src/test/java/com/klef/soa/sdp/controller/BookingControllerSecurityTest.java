package com.klef.soa.sdp.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.klef.soa.sdp.client.VehicleClient;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Booking;
import com.klef.soa.sdp.repository.BookingRepository;
import com.klef.soa.sdp.security.JwtUtil;

import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
@DisplayName("Booking Controller & Security Integration Tests (JUnit 5 + MockMvc)")
public class BookingControllerSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private BookingRepository bookingRepository;

    @MockitoBean
    private VehicleClient vehicleClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        VehicleResponse availableVehicle = new VehicleResponse();
        availableVehicle.setId(1L);
        availableVehicle.setStatus("AVAILABLE");
        availableVehicle.setPricePerDay(75.0);
        availableVehicle.setPricePerKm(12.0);
        availableVehicle.setSeatingCapacity(5);
        when(vehicleClient.getVehicleById(1L)).thenReturn(availableVehicle);

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Public Endpoint: GET /booking/ should be accessible without authentication")
    void testPublicHomeEndpoint() throws Exception {
        mockMvc.perform(get("/booking/"))
                .andExpect(status().isOk())
                .andExpect(content().string("Welcome to DriveEase Booking Service Project"));
    }

    @Test
    @DisplayName("Public Endpoint: GET /booking/checkavailability/{vehicleId} should be accessible without authentication")
    void testPublicCheckAvailabilityEndpoint() throws Exception {
        mockMvc.perform(get("/booking/checkavailability/1")
                        .param("startDate", "2026-11-01")
                        .param("endDate", "2026-11-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleId").value(1))
                .andExpect(jsonPath("$.available").isBoolean());
    }

    @Test
    @DisplayName("Security: Protected POST /booking/add without token should return 401 Unauthorized")
    void testSaveBooking_WithoutToken_ReturnsUnauthorized() throws Exception {
        String payload = """
                {
                    "userId": 1,
                    "vehicleId": 1,
                    "startDate": "2026-11-01",
                    "endDate": "2026-11-05"
                }
                """;

        mockMvc.perform(post("/booking/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Security: Protected GET /booking/displayall without token should return 401 Unauthorized")
    void testDisplayAll_WithoutToken_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/booking/displayall"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security: Protected GET /booking/displayall with CUSTOMER token should return 403 Forbidden")
    void testDisplayAll_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        mockMvc.perform(get("/booking/displayall")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("Security: Protected GET /booking/displayall with ADMIN token should return 200 OK")
    void testDisplayAll_WithAdminToken_ReturnsOk() throws Exception {
        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ROLE_ADMIN");

        mockMvc.perform(get("/booking/displayall")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Security: Protected DELETE /booking/delete/{id} with CUSTOMER token should return 403 Forbidden")
    void testDeleteBooking_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        mockMvc.perform(delete("/booking/delete/1")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Customers can read only bookings belonging to the user ID in their JWT")
    void testBookingRead_EnforcesCustomerOwnership() throws Exception {
        Booking booking = new Booking();
        booking.setUserId(90501L);
        booking.setVehicleId(90502L);
        booking.setStartDate(java.time.LocalDate.now().plusDays(10));
        booking.setEndDate(java.time.LocalDate.now().plusDays(12));
        booking.setStatus("CONFIRMED");
        booking.setTotalAmount(150.0);
        Booking saved = bookingRepository.saveAndFlush(booking);

        String ownerToken = jwtUtil.generateToken("owner@example.com", "CUSTOMER", 90501L);
        mockMvc.perform(get("/booking/display/" + saved.getId())
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(90501));

        String otherCustomerToken = jwtUtil.generateToken("other@example.com", "CUSTOMER", 90503L);
        mockMvc.perform(get("/booking/display/" + saved.getId())
                        .header("Authorization", "Bearer " + otherCustomerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Public Endpoint: GET /booking/calculate-cost returns itemized trip cost")
    void testCalculateTripCostEndpoint() throws Exception {
        mockMvc.perform(get("/booking/calculate-cost")
                        .param("vehicleId", "1")
                        .param("source", "Vijayawada")
                        .param("destination", "Guntur")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-03")
                        .param("noOfPassengers", "4")
                        .param("distanceKm", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseRentalCost").value(150.0))
                .andExpect(jsonPath("$.distanceCost").value(600.0))
                .andExpect(jsonPath("$.passengerSurcharge").value(200.0))
                .andExpect(jsonPath("$.totalCost").value(950.0));
    }
}
