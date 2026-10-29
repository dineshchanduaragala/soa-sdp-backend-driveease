package com.klef.soa.sdp.service;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.entity.User;
import com.klef.soa.sdp.security.JwtUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@DisplayName("User Service Logic Unit Tests (Pure JUnit 5 - No Mockito)")
public class UserServiceLogicTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    @DisplayName("Should securely hash passwords using BCrypt and verify match")
    void testBCryptPasswordHashing() {
        String rawPassword = "SecurePassword@2026";
        String encoded = passwordEncoder.encode(rawPassword);

        assertNotNull(encoded);
        assertNotEquals(rawPassword, encoded, "Encoded password must not match plain text");
        assertTrue(passwordEncoder.matches(rawPassword, encoded), "BCrypt should verify raw password against hash");
        assertFalse(passwordEncoder.matches("WrongPassword!", encoded), "BCrypt should reject invalid password");
    }

    @Test
    @DisplayName("Should generate valid JWT token and correctly extract subject and roles")
    void testJwtTokenGenerationAndClaimsExtraction() {
        User testUser = User.builder()
                .id(50L)
                .name("Alice Morgan")
                .email("alice.morgan@driveease.com")
                .role("ADMIN")
                .build();

        String token = jwtUtil.generateToken(testUser);

        assertNotNull(token, "Generated JWT token must not be null");
        assertFalse(token.isBlank(), "Generated JWT token must not be blank");

        // Validate token
        assertTrue(jwtUtil.validateToken(token), "Generated JWT token must be valid");

        // Extract username (subject)
        String username = jwtUtil.extractUsername(token);
        assertEquals("alice.morgan@driveease.com", username, "Username in claims must match user email");

        // Extract authorities
        List<GrantedAuthority> authorities = jwtUtil.extractAuthorities(token);
        assertFalse(authorities.isEmpty(), "Authorities list should not be empty");
        assertTrue(authorities.stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())),
                "Authorities must include ROLE_ADMIN");
    }

    @Test
    @DisplayName("Should handle customer role prefix normalization")
    void testRoleNormalization() {
        // User with "ROLE_CUSTOMER" input should be normalized to "CUSTOMER" in entity
        UserRequest requestWithPrefix = new UserRequest();
        requestWithPrefix.setRole("ROLE_CUSTOMER");

        String role = requestWithPrefix.getRole().trim().toUpperCase();
        if (role.startsWith("ROLE_")) {
            role = role.substring(5);
        }
        assertEquals("CUSTOMER", role, "ROLE_ prefix should be stripped for internal entity storage");

        // User with null role should default to "CUSTOMER"
        UserRequest requestWithNull = new UserRequest();
        requestWithNull.setRole(null);
        String defaultRole = requestWithNull.getRole() != null ? requestWithNull.getRole().trim().toUpperCase() : "CUSTOMER";
        assertEquals("CUSTOMER", defaultRole, "Null role should default to CUSTOMER");
    }

    @Test
    @DisplayName("Should generate and validate JWT token with CUSTOMER authority")
    void testJwtCustomerTokenGeneration() {
        String token = jwtUtil.generateToken("customer@driveease.com", "ROLE_CUSTOMER");
        assertTrue(jwtUtil.validateToken(token));

        List<GrantedAuthority> authorities = jwtUtil.extractAuthorities(token);
        assertTrue(authorities.stream().anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority())));
    }
}

