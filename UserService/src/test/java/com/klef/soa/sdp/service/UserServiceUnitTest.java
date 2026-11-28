package com.klef.soa.sdp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.klef.soa.sdp.client.BookingClient;
import com.klef.soa.sdp.dto.AdminUserUpdateRequest;
import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UpdateProfileRequest;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.entity.User;
import com.klef.soa.sdp.exception.DuplicateResourceException;
import com.klef.soa.sdp.exception.InvalidRequestException;
import com.klef.soa.sdp.exception.UnauthorizedException;
import com.klef.soa.sdp.repository.UserRepository;
import com.klef.soa.sdp.security.JwtUtil;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Unit Tests (Mockito + AssertJ)")
class UserServiceUnitTest {

    @Mock
    private UserRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private BookingClient bookingClient;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    @DisplayName("saveUser always assigns CUSTOMER role and encodes password")
    void saveUserAssignsCustomerRole() {
        UserRequest request = new UserRequest();
        request.setName("Alice");
        request.setEmail("alice@driveease.com");
        request.setPassword("Plain@123");
        request.setContact("9876543210");
        request.setRole("ADMIN");

        when(repository.existsByEmail("alice@driveease.com")).thenReturn(false);
        when(repository.existsByContact("9876543210")).thenReturn(false);
        when(passwordEncoder.encode("Plain@123")).thenReturn("$2a$encoded");
        when(repository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse response = userService.saveUser(request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getRole()).isEqualTo("CUSTOMER");
        assertThat(response.getDriverStatus()).isNull();
        verify(passwordEncoder).encode("Plain@123");
    }

    @Test
    @DisplayName("saveUser rejects duplicate email with DuplicateResourceException")
    void saveUserRejectsDuplicateEmail() {
        UserRequest request = new UserRequest();
        request.setEmail("dup@driveease.com");
        when(repository.existsByEmail("dup@driveease.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.saveUser(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("dup@driveease.com");
    }

    @Test
    @DisplayName("saveDriver assigns DRIVER role and defaults driverStatus to AVAILABLE")
    void saveDriverCreatesDriverAccount() {
        UserRequest request = new UserRequest();
        request.setName("Ravi");
        request.setEmail("ravi@driveease.com");
        request.setPassword("Secret@123");
        request.setContact("9876501234");
        request.setLicenseNumber("AP39-DL-9988");

        when(repository.existsByEmail("ravi@driveease.com")).thenReturn(false);
        when(repository.existsByContact("9876501234")).thenReturn(false);
        when(passwordEncoder.encode("Secret@123")).thenReturn("$2a$encoded");
        when(repository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(7L);
            return u;
        });

        UserResponse response = userService.saveDriver(request);

        assertThat(response.getRole()).isEqualTo("DRIVER");
        assertThat(response.getDriverStatus()).isEqualTo("AVAILABLE");
        assertThat(response.getLicenseNumber()).isEqualTo("AP39-DL-9988");
    }

    @Test
    @DisplayName("updateProfile updates only provided fields without changing role")
    void updateProfilePartialUpdate() {
        User existing = User.builder()
                .id(5L)
                .name("Old Name")
                .email("user@driveease.com")
                .password("$2a$old")
                .contact("9111111111")
                .role("CUSTOMER")
                .build();

        when(repository.findByEmail("user@driveease.com")).thenReturn(Optional.of(existing));
        when(repository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest partial = new UpdateProfileRequest("New Name", null, null);
        UserResponse updated = userService.updateProfile("user@driveease.com", partial);

        assertThat(updated.getName()).isEqualTo("New Name");
        assertThat(updated.getContact()).isEqualTo("9111111111");
    }

    @Test
    @DisplayName("updateUser rejects unsupported roles")
    void updateUserRejectsInvalidRole() {
        User existing = User.builder().id(5L).email("u@driveease.com").contact("9111111111").role("CUSTOMER").build();
        when(repository.findById(5L)).thenReturn(Optional.of(existing));
        when(repository.findByEmail("u@driveease.com")).thenReturn(Optional.of(existing));
        when(repository.findByContact("9111111111")).thenReturn(Optional.of(existing));

        AdminUserUpdateRequest req = new AdminUserUpdateRequest(
                "Name", "u@driveease.com", null, "9111111111", "SUPERUSER", null, null);

        assertThatThrownBy(() -> userService.updateUser(5L, req))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("SUPERUSER");
    }

    @Test
    @DisplayName("userLogin throws UnauthorizedException for wrong password")
    void userLoginRejectsWrongPassword() {
        User existing = User.builder().email("u@driveease.com").password("$2a$hash").role("CUSTOMER").build();
        when(repository.findByEmail("u@driveease.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("bad", "$2a$hash")).thenReturn(false);

        LoginRequest login = new LoginRequest();
        login.setEmail("u@driveease.com");
        login.setPassword("bad");

        assertThatThrownBy(() -> userService.userLogin(login))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("JwtUtil parses roles list and rejects expired tokens")
    void jwtUtilValidatesAndRejectsExpiredTokens() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret",
                "driveeasefleetmanagementjwtsecretkey2026driveeaseplatformsecure");
        ReflectionTestUtils.setField(util, "expiration", 60_000L);

        String validToken = util.generateToken("driver@driveease.com", "DRIVER");
        assertThat(util.validateToken(validToken)).isTrue();
        assertThat(util.extractUsername(validToken)).isEqualTo("driver@driveease.com");
        assertThat(util.extractAuthorities(validToken))
                .extracting("authority")
                .containsExactly("ROLE_DRIVER");

        ReflectionTestUtils.setField(util, "expiration", -120_000L);
        String expiredToken = util.generateToken("driver@driveease.com", "DRIVER");
        assertThat(util.validateToken(expiredToken)).isFalse();
        assertThat(List.of(validToken)).hasSize(1);
    }
}
