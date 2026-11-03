package com.klef.soa.sdp.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Validated
@RequestMapping("/vehicle")
@Tag(name = "Vehicle Fleet Management", description = "Endpoints for vehicle catalog, availability tracking, status transitions, and fleet inventory")
public class VehicleController {

    @Autowired
    private VehicleService service;

    @Value("${server.port:6002}")
    private String serverPort;

    @Operation(summary = "Get instance port", description = "Load balancing demonstration endpoint reporting which server instance handled the request")
    @GetMapping("/port")
    public ResponseEntity<Map<String, Object>> getInstancePort() {
        System.out.println(">>> [LOAD-BALANCING] Request handled by VehicleService on PORT: " + serverPort);
        return ResponseEntity.ok(Map.of(
                "service", "vehicle-service",
                "port", serverPort,
                "message", "Request successfully handled by VehicleService running on port " + serverPort
        ));
    }

    @Operation(summary = "Service health check", description = "Verify that the vehicle service is running")
    @GetMapping("/")
    public String home() {
        return "DriveEase Vehicle Service is Running...!!!";
    }

    @Operation(summary = "List all vehicles", description = "Retrieve all vehicles across the entire fleet catalog")
    @GetMapping("/displayall")
    public ResponseEntity<List<VehicleResponse>> getAllVehicles() {
        return ResponseEntity.ok(
                service.getAllVehicles()
        );
    }

    @Operation(summary = "List available vehicles", description = "Retrieve all vehicles currently in AVAILABLE state")
    @GetMapping("/available")
    public ResponseEntity<List<VehicleResponse>> getAvailableVehicles() {
        return ResponseEntity.ok(
                service.getVehiclesByStatus("AVAILABLE")
        );
    }

    @Operation(summary = "Filter vehicles by status", description = "Filter vehicles by operational status like AVAILABLE, BOOKED, MAINTENANCE")
    @GetMapping("/status/{status}")
    public ResponseEntity<List<VehicleResponse>> getVehiclesByStatus(@PathVariable String status) {
        return ResponseEntity.ok(
                service.getVehiclesByStatus(status)
        );
    }

    @Operation(summary = "Get vehicle by ID", description = "Retrieve specifications and details of a single vehicle asset by ID")
    @GetMapping("/display/{id}")
    public ResponseEntity<VehicleResponse> getVehicleById(@PathVariable Long id) {
        return ResponseEntity.ok(
                service.getVehicleById(id)
        );
    }

    @Operation(summary = "Check vehicle availability", description = "Check instant availability and daily pricing for a vehicle asset")
    @GetMapping("/checkavailability/{id}")
    public ResponseEntity<Map<String, Object>> checkAvailability(@PathVariable Long id) {
        boolean available = service.checkAvailability(id);
        VehicleResponse vehicle = service.getVehicleById(id);

        Map<String, Object> response = new HashMap<>();
        response.put("vehicleId", id);
        response.put("available", available);
        response.put("status", vehicle.getStatus());
        response.put("pricePerDay", vehicle.getPricePerDay());

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Add vehicle", description = "Administrator endpoint to add a new vehicle asset to the fleet")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/add")
    public ResponseEntity<VehicleResponse> saveVehicle(@Valid @RequestBody VehicleRequest request) {
        return new ResponseEntity<>(
                service.saveVehicle(request),
                HttpStatus.CREATED
        );
    }

    @Operation(summary = "Update vehicle", description = "Administrator endpoint to update vehicle specifications and pricing")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/update/{id}")
    public ResponseEntity<VehicleResponse> updateVehicle(
            @PathVariable Long id,
            @Valid @RequestBody VehicleRequest request) {
        return ResponseEntity.ok(
                service.updateVehicle(id, request)
        );
    }

    @Operation(summary = "Delete vehicle", description = "Administrator endpoint to remove a vehicle asset from the fleet")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteVehicle(@PathVariable Long id) {
        service.deleteVehicle(id);
        return ResponseEntity.ok("Vehicle deleted successfully.");
    }

    @Operation(summary = "Update vehicle status", description = "Restricted endpoint used by Booking Service or an administrator to transition vehicle state")
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE')")
    @PutMapping("/updatestatus/{id}")
    public ResponseEntity<VehicleResponse> updateVehicleStatus(
            @PathVariable Long id,
            @RequestParam String status) {
        return ResponseEntity.ok(
                service.updateVehicleStatus(id, status)
        );
    }
}
