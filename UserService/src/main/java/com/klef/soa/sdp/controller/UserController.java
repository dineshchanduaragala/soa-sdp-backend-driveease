package com.klef.soa.sdp.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.klef.soa.sdp.dto.AdminUserUpdateRequest;
import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UpdateProfileRequest;
import com.klef.soa.sdp.dto.UserBookingsResponse;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Validated
@RequestMapping("/user")
@Tag(name = "User Management", description = "Endpoints for user authentication, registration, profiles, and administration")
public class UserController {

    @Autowired
    private UserService service;

    @Value("${server.port:6001}")
    private String serverPort;

    @Operation(summary = "Get instance port", description = "Load balancing demonstration endpoint reporting which server instance handled the request")
    @GetMapping("/port")
    public ResponseEntity<Map<String, Object>> getInstancePort() {
        System.out.println(">>> [LOAD-BALANCING] Request handled by UserService on PORT: " + serverPort);
        return ResponseEntity.ok(Map.of(
                "service", "user-service",
                "port", serverPort,
                "message", "Request successfully handled by UserService running on port " + serverPort
        ));
    }

    @Operation(summary = "Service health check", description = "Verify that the user service is running")
    @GetMapping("/")
    public String home() {
        return "DriveEase User Service Project";
    }

    @Operation(summary = "Register user", description = "Public endpoint to register a customer account; administrator roles cannot be assigned during registration")
    @PostMapping("/add")
    public ResponseEntity<UserResponse> saveUser(@Valid @RequestBody UserRequest request) {
        return new ResponseEntity<>(
                service.saveUser(request),
                HttpStatus.CREATED
        );
    }

    @Operation(summary = "User login", description = "Authenticate credentials and generate a signed JWT bearer token")
    @PostMapping("/login")
    public ResponseEntity<UserResponse> userLogin(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(
                service.userLogin(request)
        );
    }

    @Operation(summary = "Get current user profile", description = "Retrieve profile details of the authenticated user")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping("/profile")
    public ResponseEntity<UserResponse> getProfile(Principal principal) {
        return ResponseEntity.ok(
                service.getProfile(principal.getName())
        );
    }

    @Operation(summary = "Get user profile with rental bookings", description = "Retrieve user profile along with all rental bookings via Feign client")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping("/profile/bookings")
    public ResponseEntity<UserBookingsResponse> getProfileWithBookings(Principal principal) {
        return ResponseEntity.ok(
                service.getUserWithBookings(principal.getName())
        );
    }

    @Operation(summary = "Update current user profile", description = "Update profile details of the authenticated user")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateProfile(
            Principal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(
                service.updateProfile(principal.getName(), request)
        );
    }

    @Operation(summary = "Register driver", description = "Administrator endpoint to create a driver account")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/drivers")
    public ResponseEntity<UserResponse> saveDriver(@Valid @RequestBody UserRequest request) {
        return new ResponseEntity<>(
                service.saveDriver(request),
                HttpStatus.CREATED
        );
    }

    @Operation(summary = "List all drivers", description = "Administrator endpoint to retrieve all registered drivers")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/drivers")
    public ResponseEntity<List<UserResponse>> getAllDrivers() {
        return ResponseEntity.ok(
                service.getAllDrivers()
        );
    }

    @Operation(summary = "Retrieve all registered users", description = "Administrator endpoint to retrieve all user accounts")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/displayall")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(
                service.getAllUsers()
        );
    }

    @Operation(summary = "Retrieve user by ID", description = "Retrieve details of a specific user by their ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping("/display/{id}")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.getUserById(id, authentication.getName(), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Retrieve user with bookings by ID", description = "Administrator endpoint to retrieve a user and their rental bookings by ID")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/display/{id}/bookings")
    public ResponseEntity<UserBookingsResponse> getUserBookingsById(@PathVariable Long id) {
        return ResponseEntity.ok(
                service.getUserWithBookingsById(id)
        );
    }

    @Operation(summary = "Update user by ID", description = "Administrator endpoint to update user details and role assignments")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/update/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUserUpdateRequest request) {
        return ResponseEntity.ok(
                service.updateUser(id, request)
        );
    }

    @Operation(summary = "Delete user by ID", description = "Administrator endpoint to remove a user account")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Long id) {
        service.deleteUser(id);
        return ResponseEntity.ok("User deleted successfully.");
    }

    private boolean isAdministrator(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
