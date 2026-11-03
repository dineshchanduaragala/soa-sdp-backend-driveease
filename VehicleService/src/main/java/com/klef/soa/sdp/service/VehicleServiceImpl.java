package com.klef.soa.sdp.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.entity.Vehicle;
import com.klef.soa.sdp.exception.InvalidVehicleStatusException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.VehicleRepository;

@Service
public class VehicleServiceImpl implements VehicleService {

    private static final Set<String> VALID_STATUSES = Set.of(
            "AVAILABLE", "BOOKED", "RENTED", "MAINTENANCE", "OUT_OF_SERVICE", "DECOMMISSIONED");

    @Autowired
    private VehicleRepository repository;

    @Override
    public VehicleResponse saveVehicle(VehicleRequest request) {
        String status = (request.getStatus() != null && !request.getStatus().isBlank()) 
                        ? request.getStatus().toUpperCase() 
                        : "AVAILABLE";

        Vehicle vehicle = Vehicle.builder()
                .vehicleNumber(request.getVehicleNumber())
                .name(request.getName())
                .brand(request.getBrand())
                .model(request.getModel())
                .category(request.getCategory())
                .pricePerDay(request.getPricePerDay())
                .status(status)
                .location(request.getLocation())
                .fuelType(request.getFuelType())
                .seatingCapacity(request.getSeatingCapacity())
                .build();

        Vehicle saved = repository.save(vehicle);
        return mapToResponse(saved);
    }

    @Override
    public List<VehicleResponse> getAllVehicles() {
        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    public VehicleResponse getVehicleById(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return mapToResponse(vehicle);
    }

    @Override
    public VehicleResponse updateVehicle(Long id, VehicleRequest request) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));

        if (request.getVehicleNumber() != null && !request.getVehicleNumber().isBlank()) {
            vehicle.setVehicleNumber(request.getVehicleNumber());
        }
        vehicle.setName(request.getName());
        vehicle.setBrand(request.getBrand());
        vehicle.setModel(request.getModel());
        vehicle.setCategory(request.getCategory());
        vehicle.setPricePerDay(request.getPricePerDay());
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            vehicle.setStatus(request.getStatus().toUpperCase());
        }
        vehicle.setLocation(request.getLocation());
        vehicle.setFuelType(request.getFuelType());
        vehicle.setSeatingCapacity(request.getSeatingCapacity());

        Vehicle updated = repository.save(vehicle);
        return mapToResponse(updated);
    }

    @Override
    public void deleteVehicle(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        repository.delete(vehicle);
    }

    @Override
    public VehicleResponse updateVehicleStatus(Long id, String status) {
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new InvalidVehicleStatusException("Unsupported vehicle status: " + status);
        }

        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));

        vehicle.setStatus(normalizedStatus);
        Vehicle saved = repository.save(vehicle);
        return mapToResponse(saved);
    }

    @Override
    public boolean checkAvailability(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return "AVAILABLE".equalsIgnoreCase(vehicle.getStatus());
    }

    @Override
    public List<VehicleResponse> getVehiclesByStatus(String status) {
        return repository.findByStatus(status.toUpperCase())
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private VehicleResponse mapToResponse(Vehicle vehicle) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .vehicleNumber(vehicle.getVehicleNumber())
                .name(vehicle.getName())
                .brand(vehicle.getBrand())
                .model(vehicle.getModel())
                .category(vehicle.getCategory())
                .pricePerDay(vehicle.getPricePerDay())
                .status(vehicle.getStatus())
                .location(vehicle.getLocation())
                .fuelType(vehicle.getFuelType())
                .seatingCapacity(vehicle.getSeatingCapacity())
                .build();
    }
}
