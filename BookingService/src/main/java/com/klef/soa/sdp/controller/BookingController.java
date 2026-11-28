package com.klef.soa.sdp.controller;

import java.time.LocalDate;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.klef.soa.sdp.dto.BookingRequest;
import com.klef.soa.sdp.dto.BookingResponse;
import com.klef.soa.sdp.dto.BookingUpdateRequest;
import com.klef.soa.sdp.dto.TripCostResponse;
import com.klef.soa.sdp.service.BookingService;
import com.klef.soa.sdp.security.JwtAuthenticationDetails;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Validated
@RequestMapping("/booking")
@Tag(name = "Booking & Reservation Management", description = "Endpoints for rental reservations, collision prevention, lifecycle transitions, and returns")
public class BookingController {

    @Autowired
    private BookingService service;

    @Value("${server.port:6003}")
    private String serverPort;

    @Operation(summary = "Get instance port", description = "Load balancing demonstration endpoint reporting which server instance handled the request")
    @GetMapping("/port")
    public ResponseEntity<Map<String, Object>> getInstancePort() {
        System.out.println(">>> [LOAD-BALANCING] Request handled by BookingService on PORT: " + serverPort);
        return ResponseEntity.ok(Map.of(
                "service", "booking-service",
                "port", serverPort,
                "message", "Request successfully handled by BookingService running on port " + serverPort
        ));
    }

    @Operation(summary = "Service health check", description = "Verify that the booking service is running")
    @GetMapping("/")
    public String home() {
        return "Welcome to DriveEase Booking Service Project";
    }

    @Operation(summary = "Create booking", description = "Customer or Admin creates a new rental booking with temporal overlap collision checks")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PostMapping("/add")
    public ResponseEntity<BookingResponse> saveBooking(
            @Valid @RequestBody BookingRequest request,
            Authentication authentication) {
        return new ResponseEntity<>(
                service.saveBooking(request, requesterUserId(authentication), isAdministrator(authentication)),
                HttpStatus.CREATED
        );
    }

    @Operation(summary = "Get booking by ID", description = "Retrieve details of a specific reservation by ID")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping("/display/{id}")
    public ResponseEntity<BookingResponse> getBookingById(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.getBookingById(
                        id, requesterUserId(authentication), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Update booking", description = "Modify reservation dates or vehicle selection for an active booking")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PutMapping("/update/{id}")
    public ResponseEntity<BookingResponse> updateBooking(
            @PathVariable Long id,
            @Valid @RequestBody BookingUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.updateBooking(
                        id, request, requesterUserId(authentication), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Cancel booking", description = "Cancel an active reservation and recalculate vehicle status from remaining active bookings")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PutMapping("/cancel/{id}")
    public ResponseEntity<BookingResponse> cancelBooking(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.cancelBooking(
                        id, requesterUserId(authentication), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Start trip", description = "Transition a confirmed booking to ACTIVE and assign the trip to the vehicle")
    @PreAuthorize("hasAnyRole('ADMIN', 'DRIVER')")
    @PutMapping("/start/{id}")
    public ResponseEntity<BookingResponse> startTrip(@PathVariable Long id) {
        return ResponseEntity.ok(
                service.startTrip(id)
        );
    }

    @Operation(summary = "Process vehicle return", description = "Complete rental lifecycle and recalculate vehicle status from remaining active bookings")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @PutMapping("/return/{id}")
    public ResponseEntity<BookingResponse> returnVehicle(
            @PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.returnVehicle(
                        id, requesterUserId(authentication), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Calculate trip cost", description = "Calculate itemized trip cost using vehicle daily/km rates, route distance, and passenger count")
    @GetMapping("/calculate-cost")
    public ResponseEntity<TripCostResponse> calculateTripCost(
            @RequestParam Long vehicleId,
            @RequestParam String source,
            @RequestParam String destination,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            @RequestParam(defaultValue = "1") Integer noOfPassengers,
            @RequestParam(required = false) Double distanceKm) {
        return ResponseEntity.ok(
                service.calculateTripCost(
                        vehicleId, source, destination, startDate, endDate, noOfPassengers, distanceKm)
        );
    }

    @Operation(summary = "Check date range availability", description = "Check if a vehicle is available for a given start and end date range without booking")
    @GetMapping("/checkavailability/{vehicleid}")
    public ResponseEntity<Map<String, Object>> checkAvailability(
            @PathVariable Long vehicleid,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate) {
        boolean available = service.checkAvailability(vehicleid, startDate, endDate);
        return ResponseEntity.ok(
                Map.of(
                        "vehicleId", vehicleid,
                        "startDate", startDate,
                        "endDate", endDate,
                        "available", available
                )
        );
    }

    @Operation(summary = "Get bookings by user ID", description = "Retrieve all reservations for a specific user (used by User Service Feign client)")
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
    @GetMapping("/displaybyuser")
    public ResponseEntity<List<BookingResponse>> displayBookingsByUserId(
            @RequestParam(required = false) Long userid,
            Authentication authentication) {
        return ResponseEntity.ok(
                service.getAllBookingsByUserId(
                        userid, requesterUserId(authentication), isAdministrator(authentication))
        );
    }

    @Operation(summary = "Get all bookings", description = "Administrator endpoint to retrieve all reservations across the platform")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/displayall")
    public ResponseEntity<List<BookingResponse>> getAllBookings() {
        return ResponseEntity.ok(
                service.getAllBookings()
        );
    }

    @Operation(summary = "Get bookings by vehicle ID", description = "Administrator endpoint to retrieve booking history for a specific vehicle asset")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/displaybyvehicle")
    public ResponseEntity<List<BookingResponse>> displayBookingsByVehicleId(@RequestParam Long vehicleid) {
        return ResponseEntity.ok(
                service.getAllBookingsByVehicleId(vehicleid)
        );
    }

    @Operation(summary = "Get bookings by status", description = "Administrator endpoint to filter reservations by status (e.g. CONFIRMED, CANCELLED, COMPLETED)")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/displaybystatus")
    public ResponseEntity<List<BookingResponse>> displayBookingsByStatus(@RequestParam String status) {
        return ResponseEntity.ok(
                service.getAllBookingsByStatus(status)
        );
    }

    @Operation(summary = "Delete booking", description = "Administrator endpoint to delete an inactive booking record")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteBooking(@PathVariable Long id) {
        service.deleteBooking(id);
        return ResponseEntity.ok("Booking deleted successfully.");
    }

    private Long requesterUserId(Authentication authentication) {
        if (isAdministrator(authentication)) {
            return null;
        }
        if (authentication.getDetails() instanceof JwtAuthenticationDetails details
                && details.userId() != null) {
            return details.userId();
        }
        throw new org.springframework.security.access.AccessDeniedException(
                "Authenticated user ID is missing from the access token");
    }

    private boolean isAdministrator(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
