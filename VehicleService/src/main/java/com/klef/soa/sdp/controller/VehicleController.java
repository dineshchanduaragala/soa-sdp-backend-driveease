package com.klef.soa.sdp.controller;

import java.util.HashMap;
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

import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.service.VehicleService;

import jakarta.validation.Valid;

@RestController
@Validated
@RequestMapping("/vehicle")
public class VehicleController {

    @Autowired
    private VehicleService service;

    // =========================================================
    // PUBLIC ENDPOINTS
    // =========================================================

    /**
     * Vehicle service health / welcome endpoint
     */
    @GetMapping("/")
    public String home() {
        return "DriveEase Vehicle Service is Running...!!!";
    }

    /**
     * Get all vehicles
     */
    @GetMapping("/displayall")
    public ResponseEntity<List<VehicleResponse>> getAllVehicles() {
        return ResponseEntity.ok(
                service.getAllVehicles()
        );
    }

    /**
     * Get all currently available vehicles
     */
    @GetMapping("/available")
    public ResponseEntity<List<VehicleResponse>> getAvailableVehicles() {
        return ResponseEntity.ok(
                service.getVehiclesByStatus("AVAILABLE")
        );
    }

    /**
     * Get vehicles by status
     *
     * Example:
     * /vehicle/status/AVAILABLE
     * /vehicle/status/BOOKED
     * /vehicle/status/MAINTENANCE
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<VehicleResponse>> getVehiclesByStatus(
            @PathVariable String status) {

        return ResponseEntity.ok(
                service.getVehiclesByStatus(status)
        );
    }

    /**
     * Get vehicle by ID
     */
    @GetMapping("/display/{id}")
    public ResponseEntity<VehicleResponse> getVehicleById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                service.getVehicleById(id)
        );
    }

    /**
     * Check whether a vehicle is currently available
     */
    @GetMapping("/checkavailability/{id}")
    public ResponseEntity<Map<String, Object>> checkAvailability(
            @PathVariable Long id) {

        boolean available = service.checkAvailability(id);

        VehicleResponse vehicle =
                service.getVehicleById(id);

        Map<String, Object> response =
                new HashMap<>();

        response.put("vehicleId", id);
        response.put("available", available);
        response.put("status", vehicle.getStatus());
        response.put("pricePerDay", vehicle.getPricePerDay());

        return ResponseEntity.ok(response);
    }

    // =========================================================
    // ADMIN ENDPOINTS
    // =========================================================

    /**
     * Add a new vehicle
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/add")
    public ResponseEntity<VehicleResponse> saveVehicle(
            @Valid @RequestBody VehicleRequest request) {

        return new ResponseEntity<>(
                service.saveVehicle(request),
                HttpStatus.CREATED
        );
    }

    /**
     * Update vehicle details
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/update/{id}")
    public ResponseEntity<VehicleResponse> updateVehicle(
            @PathVariable Long id,
            @Valid @RequestBody VehicleRequest request) {

        return ResponseEntity.ok(
                service.updateVehicle(id, request)
        );
    }

    /**
     * Delete vehicle
     */
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteVehicle(
            @PathVariable Long id) {

        service.deleteVehicle(id);

        return ResponseEntity.ok(
                "Vehicle deleted successfully."
        );
    }

    // =========================================================
    // INTERNAL SERVICE-TO-SERVICE ENDPOINT
    // =========================================================

    /**
     * Update vehicle status.
     *
     * Used by Booking Service through VehicleClient
     * during booking and return operations.
     *
     * Example:
     * /vehicle/updatestatus/101?status=BOOKED
     * /vehicle/updatestatus/101?status=AVAILABLE
     */
    
    
    @PutMapping("/updatestatus/{id}")
    public ResponseEntity<VehicleResponse> updateVehicleStatus(
            @PathVariable Long id,
            @RequestParam String status) {

        return ResponseEntity.ok(
                service.updateVehicleStatus(id, status)
        );
    }
}