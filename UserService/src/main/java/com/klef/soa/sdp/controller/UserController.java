package com.klef.soa.sdp.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.klef.soa.sdp.dto.LoginRequest;
import com.klef.soa.sdp.dto.UserBookingsResponse;
import com.klef.soa.sdp.dto.UserRequest;
import com.klef.soa.sdp.dto.UserResponse;
import com.klef.soa.sdp.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@Validated
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    @GetMapping("/")
    public String home() {
        return "DriveEase User Service Project";
    }

    @PostMapping("/add")
    public ResponseEntity<UserResponse> saveUser(
            @Valid @RequestBody UserRequest request) {

        return new ResponseEntity<>(
            service.saveUser(request),
            HttpStatus.CREATED
        );
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> userLogin(
            @Valid @RequestBody LoginRequest request) {

        return ResponseEntity.ok(
            service.userLogin(request)
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping({"/profile", "/displayprofile"})
    public ResponseEntity<UserResponse> getProfile(Principal principal) {
        return ResponseEntity.ok(
            service.getProfile(principal.getName())
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping({"/profile/bookings", "/displayprofilebookings"})
    public ResponseEntity<UserBookingsResponse> getProfileWithBookings(Principal principal) {
        return ResponseEntity.ok(
            service.getUserWithBookings(principal.getName())
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PutMapping({"/updateprofile", "/profile"})
    public ResponseEntity<UserResponse> updateProfile(
            Principal principal,
            @RequestBody UserRequest request) {

        return ResponseEntity.ok(
            service.updateProfile(principal.getName(), request)
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/displayall")
    public ResponseEntity<List<UserResponse>> getAllUsers() {

        return ResponseEntity.ok(
            service.getAllUsers()
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/display/{id}")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            service.getUserById(id)
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/display/{id}/bookings")
    public ResponseEntity<UserBookingsResponse> getUserBookingsById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            service.getUserWithBookingsById(id)
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/update/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {

        return ResponseEntity.ok(
            service.updateUser(id, request)
        );
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteUser(
            @PathVariable Long id) {

        service.deleteUser(id);

        return ResponseEntity.ok(
            "User deleted successfully."
        );
    }
}