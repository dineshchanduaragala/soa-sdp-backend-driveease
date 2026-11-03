package com.klef.soa.sdp.service;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.exception.UnauthorizedException;
import com.klef.soa.sdp.repository.UserRepository;
import com.klef.soa.sdp.security.JwtUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
@DisplayName("User Service Integration Tests (JUnit 5)")
class UserServiceIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    @DisplayName("Signup persists a customer account with an encoded password")
    void signupPersistsCustomerAndEncodedPassword() {
        UserRequest request = userRequest("ADMIN");

        var response = userService.saveUser(request);
        var savedUser = userRepository.findById(response.getId()).orElseThrow();

        assertEquals("CUSTOMER", response.getRole());
        assertEquals("CUSTOMER", savedUser.getRole());
        assertFalse(savedUser.getPassword().equals(request.getPassword()));
        assertTrue(passwordEncoder.matches(request.getPassword(), savedUser.getPassword()));
    }

    @Test
    @DisplayName("Signup without a requested role persists a customer account")
    void signupWithoutRolePersistsCustomer() {
        UserRequest request = userRequest(null);

        var response = userService.saveUser(request);

        assertEquals("CUSTOMER", response.getRole());
        assertEquals("CUSTOMER",
                userRepository.findById(response.getId()).orElseThrow().getRole());
    }

    @Test
    @DisplayName("Login returns a valid JWT for the persisted account")
    void loginReturnsTokenForPersistedUser() {
        UserRequest signup = userRequest(null);
        userService.saveUser(signup);

        LoginRequest login = new LoginRequest();
        login.setEmail(signup.getEmail());
        login.setPassword(signup.getPassword());
        var response = userService.userLogin(login);

        assertNotNull(response.getToken());
        assertTrue(jwtUtil.validateToken(response.getToken()));
        assertEquals(signup.getEmail(), jwtUtil.extractUsername(response.getToken()));
        assertEquals("ROLE_CUSTOMER",
                jwtUtil.extractAuthorities(response.getToken()).get(0).getAuthority());
    }

    @Test
    @DisplayName("Login rejects an incorrect password for a persisted account")
    void loginRejectsIncorrectPassword() {
        UserRequest signup = userRequest(null);
        userService.saveUser(signup);

        LoginRequest login = new LoginRequest();
        login.setEmail(signup.getEmail());
        login.setPassword("incorrect-password");

        assertThrows(UnauthorizedException.class, () -> userService.userLogin(login));
    }

    @Test
    @DisplayName("Customer can read their own profile but not another customer's profile")
    void customerProfileAccessIsRestrictedToOwner() {
        UserRequest signup = userRequest(null);
        var owner = userService.saveUser(signup);

        assertEquals(owner.getId(),
                userService.getUserById(owner.getId(), signup.getEmail(), false).getId());
        assertThrows(AccessDeniedException.class,
                () -> userService.getUserById(owner.getId(), "different@example.com", false));
    }

    private UserRequest userRequest(String role) {
        String unique = UUID.randomUUID().toString();
        UserRequest request = new UserRequest();
        request.setName("Integration Test User");
        request.setEmail("user-" + unique + "@example.com");
        request.setPassword("SecurePassword@2026");
        request.setContact("6" + String.format("%09d", Math.abs(unique.hashCode()) % 1_000_000_000));
        request.setRole(role);
        return request;
    }
}
