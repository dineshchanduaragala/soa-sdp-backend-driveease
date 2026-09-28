package com.klef.soa.sdp.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import com.klef.soa.sdp.service.BookingService;

import jakarta.validation.Valid;

@RestController
@Validated
@RequestMapping("/booking")
public class BookingController {

        @Autowired
        private BookingService service;

        // =========================================================
        // PUBLIC / SERVICE ENDPOINT
        // =========================================================

        /**
         * Booking service health / welcome endpoint
         */
        @GetMapping("/")
        public String home() {
                return "Welcome to DriveEase Booking Service Project";
        }

        // =========================================================
        // BOOKING OPERATIONS
        // =========================================================

        /**
         * Create a new booking
         *
         * CUSTOMER / ADMIN
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @PostMapping("/add")
        public ResponseEntity<BookingResponse> saveBooking(
                        @Valid @RequestBody BookingRequest request) {

                return new ResponseEntity<>(
                                service.saveBooking(request),
                                HttpStatus.CREATED);
        }

        /**
         * Get booking by ID
         *
         * CUSTOMER / ADMIN
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @GetMapping("/display/{id}")
        public ResponseEntity<BookingResponse> getBookingById(
                        @PathVariable Long id) {

                return ResponseEntity.ok(
                                service.getBookingById(id));
        }

        /**
         * Update booking
         *
         * CUSTOMER / ADMIN
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @PutMapping("/update/{id}")
        public ResponseEntity<BookingResponse> updateBooking(
                        @PathVariable Long id,
                        @Valid @RequestBody BookingRequest request) {

                return ResponseEntity.ok(
                                service.updateBooking(id, request));
        }

        /**
         * Cancel booking
         *
         * CUSTOMER / ADMIN
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @PutMapping("/cancel/{id}")
        public ResponseEntity<BookingResponse> cancelBooking(
                        @PathVariable Long id) {

                return ResponseEntity.ok(
                                service.cancelBooking(id));
        }

        /**
         * Return vehicle and complete booking
         *
         * CUSTOMER / ADMIN
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @PutMapping("/return/{id}")
        public ResponseEntity<BookingResponse> returnVehicle(
                        @PathVariable Long id) {

                return ResponseEntity.ok(
                                service.returnVehicle(id));
        }

        /**
         * Check vehicle availability for a date range
         */
        @GetMapping("/checkavailability/{vehicleid}")
        public ResponseEntity<Map<String, Object>> checkAvailability(
                        @PathVariable Long vehicleid,
                        @RequestParam LocalDate startDate,
                        @RequestParam LocalDate endDate) {

                boolean available = service.checkAvailability(
                                vehicleid,
                                startDate,
                                endDate);

                return ResponseEntity.ok(
                                Map.of(
                                                "vehicleId", vehicleid,
                                                "startDate", startDate,
                                                "endDate", endDate,
                                                "available", available));
        }

        // =========================================================
        // USER-RELATED BOOKING OPERATIONS
        // =========================================================

        /**
         * Get all bookings belonging to a user
         *
         * Used by User Service through BookingClient
         *
         * Example:
         * GET /booking/displaybyuser?userid=1
         */
        @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER')")
        @GetMapping("/displaybyuser")
        public ResponseEntity<List<BookingResponse>> displayBookingsByUserId(
                        @RequestParam Long userid) {

                return ResponseEntity.ok(
                                service.getAllBookingsByUserId(userid));
        }

        // =========================================================
        // ADMIN OPERATIONS
        // =========================================================

        /**
         * Get all bookings
         */
        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/displayall")
        public ResponseEntity<List<BookingResponse>> getAllBookings() {

                return ResponseEntity.ok(
                                service.getAllBookings());
        }

        /**
         * Get booking history for a specific vehicle
         */
        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/displaybyvehicle")
        public ResponseEntity<List<BookingResponse>> displayBookingsByVehicleId(
                        @RequestParam Long vehicleid) {

                return ResponseEntity.ok(
                                service.getAllBookingsByVehicleId(vehicleid));
        }

        /**
         * Get bookings by status
         */
        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping("/displaybystatus")
        public ResponseEntity<List<BookingResponse>> displayBookingsByStatus(
                        @RequestParam String status) {

                return ResponseEntity.ok(
                                service.getAllBookingsByStatus(status));
        }

        /**
         * Delete booking
         */
        @PreAuthorize("hasRole('ADMIN')")
        @DeleteMapping("/delete/{id}")
        public ResponseEntity<String> deleteBooking(
                        @PathVariable Long id) {

                service.deleteBooking(id);

                return ResponseEntity.ok(
                                "Booking deleted successfully.");
        }
}