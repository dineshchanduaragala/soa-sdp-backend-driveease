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

import com.klef.soa.sdp.security.JwtUtil;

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
@DisplayName("User Controller & Security Integration Tests (JUnit 5 + MockMvc)")
public class UserControllerSecurityTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtUtil jwtUtil;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Public Endpoint: GET /user/ should be accessible without authentication")
    void testPublicHomeEndpoint() throws Exception {
        mockMvc.perform(get("/user/"))
                .andExpect(status().isOk())
                .andExpect(content().string("DriveEase User Service Project"));
    }

    @Test
    @DisplayName("Security: Protected GET /user/displayall should return 401 Unauthorized when token is missing")
    void testDisplayAll_WithoutToken_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/user/displayall"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Security: Protected GET /user/displayall with CUSTOMER token should return 403 Forbidden")
    void testDisplayAll_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        mockMvc.perform(get("/user/displayall")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("Security: Protected GET /user/displayall with ADMIN token should return 200 OK")
    void testDisplayAll_WithAdminToken_ReturnsOk() throws Exception {
        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ROLE_ADMIN");

        mockMvc.perform(get("/user/displayall")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Security: Protected DELETE /user/delete/{id} with CUSTOMER token should return 403 Forbidden")
    void testDeleteUser_WithCustomerToken_ReturnsForbidden() throws Exception {
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        mockMvc.perform(delete("/user/delete/99")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Protected GET /user/profile without token should return 401 Unauthorized")
    void testGetProfile_WithoutToken_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/user/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security: Invalid or tampered Bearer token should return 401 Unauthorized")
    void testInvalidToken_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/user/displayall")
                        .header("Authorization", "Bearer invalid.tampered.token.here"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Public Endpoint: POST /user/login with invalid credentials should return 401/404 handled error")
    void testLoginWithNonExistentUser() throws Exception {
        String loginPayload = """
                {
                    "email": "nonexistent@driveease.com",
                    "password": "WrongPassword123!"
                }
                """;

        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Validation & Conflict: Duplicate registration returns 409 Conflict")
    void testDuplicateRegistration_ReturnsConflict() throws Exception {
        String payload = """
                {
                    "name": "Duplicate Test",
                    "email": "dup-user@driveease.com",
                    "password": "Password@2026",
                    "contact": "9876543210"
                }
                """;

        mockMvc.perform(post("/user/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/user/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Profile: Customer can update only name via PUT /user/profile without resending email or password")
    void testPartialProfileUpdate_Succeeds() throws Exception {
        String registerPayload = """
                {
                    "name": "Before Name",
                    "email": "partial-profile@driveease.com",
                    "password": "Password@2026",
                    "contact": "9876543211"
                }
                """;
        mockMvc.perform(post("/user/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated());

        String token = jwtUtil.generateToken("partial-profile@driveease.com", "ROLE_CUSTOMER");
        mockMvc.perform(put("/user/profile")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"After Name\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("After Name"))
                .andExpect(jsonPath("$.email").value("partial-profile@driveease.com"));
    }

    @Test
    @DisplayName("Drivers: ADMIN can create and list drivers, CUSTOMER is forbidden")
    void testDriverRegistrationAndListing() throws Exception {
        String adminToken = jwtUtil.generateToken("admin@driveease.com", "ROLE_ADMIN");
        String customerToken = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");

        String driverPayload = """
                {
                    "name": "Ravi Driver",
                    "email": "ravi.driver@driveease.com",
                    "password": "Password@2026",
                    "contact": "9876543212",
                    "licenseNumber": "AP39-DL-2026001"
                }
                """;

        mockMvc.perform(post("/user/drivers")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(driverPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/user/drivers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(driverPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DRIVER"))
                .andExpect(jsonPath("$.licenseNumber").value("AP39-DL-2026001"))
                .andExpect(jsonPath("$.driverStatus").value("AVAILABLE"));

        mockMvc.perform(get("/user/drivers")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}
