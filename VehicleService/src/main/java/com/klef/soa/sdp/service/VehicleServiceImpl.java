package com.klef.soa.sdp.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.klef.soa.sdp.dto.TrackingUpdateRequest;
import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.dto.VehicleTrackingResponse;
import com.klef.soa.sdp.entity.Vehicle;
import com.klef.soa.sdp.entity.VehicleTracking;
import com.klef.soa.sdp.exception.DuplicateResourceException;
import com.klef.soa.sdp.exception.InvalidVehicleStatusException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;
import com.klef.soa.sdp.repository.VehicleRepository;
import com.klef.soa.sdp.repository.VehicleTrackingRepository;

@Service
public class VehicleServiceImpl implements VehicleService {

    private static final Set<String> VALID_STATUSES = Set.of(
            "AVAILABLE", "BOOKED", "RENTED", "MAINTENANCE", "OUT_OF_SERVICE", "DECOMMISSIONED");
    private static final Set<String> VALID_TRACKING_STATUSES = Set.of(
            "IDLE", "EN_ROUTE", "ARRIVED", "DELAYED");

    @Autowired
    private VehicleRepository repository;

    @Autowired
    private VehicleTrackingRepository trackingRepository;

    @Override
    @Transactional
    public VehicleResponse saveVehicle(VehicleRequest request) {
        if (repository.existsByVehicleNumber(request.getVehicleNumber())) {
            throw new DuplicateResourceException(
                    "Vehicle number already exists: " + request.getVehicleNumber());
        }

        String status = (request.getStatus() != null && !request.getStatus().isBlank())
                        ? normalizeAndValidateStatus(request.getStatus())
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
                .pricePerKm(request.getPricePerKm())
                .assignedDriverId(request.getAssignedDriverId())
                .currentLocation(request.getCurrentLocation() != null ? request.getCurrentLocation() : request.getLocation())
                .build();

        Vehicle saved = repository.save(vehicle);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getAllVehicles() {
        return repository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse getVehicleById(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return mapToResponse(vehicle);
    }

    @Override
    @Transactional
    public VehicleResponse updateVehicle(Long id, VehicleRequest request) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));

        if (request.getVehicleNumber() != null && !request.getVehicleNumber().isBlank()) {
            repository.findByVehicleNumber(request.getVehicleNumber())
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        throw new DuplicateResourceException(
                                "Vehicle number already exists: " + request.getVehicleNumber());
                    });
            vehicle.setVehicleNumber(request.getVehicleNumber());
        }
        vehicle.setName(request.getName());
        vehicle.setBrand(request.getBrand());
        vehicle.setModel(request.getModel());
        vehicle.setCategory(request.getCategory());
        vehicle.setPricePerDay(request.getPricePerDay());
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            vehicle.setStatus(normalizeAndValidateStatus(request.getStatus()));
        }
        vehicle.setLocation(request.getLocation());
        vehicle.setFuelType(request.getFuelType());
        vehicle.setSeatingCapacity(request.getSeatingCapacity());
        if (request.getPricePerKm() != null) {
            vehicle.setPricePerKm(request.getPricePerKm());
        }
        if (request.getAssignedDriverId() != null) {
            vehicle.setAssignedDriverId(request.getAssignedDriverId());
        }
        if (request.getCurrentLocation() != null && !request.getCurrentLocation().isBlank()) {
            vehicle.setCurrentLocation(request.getCurrentLocation());
        }

        Vehicle updated = repository.save(vehicle);
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public void deleteVehicle(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        repository.delete(vehicle);
    }

    @Override
    @Transactional
    public VehicleResponse updateVehicleStatus(Long id, String status) {
        String normalizedStatus = normalizeAndValidateStatus(status);

        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));

        vehicle.setStatus(normalizedStatus);
        Vehicle saved = repository.save(vehicle);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean checkAvailability(Long id) {
        Vehicle vehicle = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return "AVAILABLE".equalsIgnoreCase(vehicle.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesByStatus(String status) {
        return mapList(repository.findByStatus(status.toUpperCase()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesByCategory(String category) {
        return mapList(repository.findByCategory(category));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesByLocation(String location) {
        return mapList(repository.findByLocation(location));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesByFuelType(String fuelType) {
        return mapList(repository.findByFuelType(fuelType));
    }

    @Override
    @Transactional
    public VehicleResponse assignDriver(Long vehicleId, Long driverId) {
        Vehicle vehicle = repository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));
        vehicle.setAssignedDriverId(driverId);
        return mapToResponse(repository.save(vehicle));
    }

    @Override
    @Transactional
    public VehicleResponse unassignDriver(Long vehicleId) {
        Vehicle vehicle = repository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));
        vehicle.setAssignedDriverId(null);
        return mapToResponse(repository.save(vehicle));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getVehiclesByDriver(Long driverId) {
        return mapList(repository.findByAssignedDriverId(driverId));
    }

    @Override
    @Transactional
    public VehicleResponse assignTrip(Long vehicleId, Long bookingId) {
        Vehicle vehicle = repository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));
        if (bookingId != null && ("MAINTENANCE".equalsIgnoreCase(vehicle.getStatus())
                || "OUT_OF_SERVICE".equalsIgnoreCase(vehicle.getStatus())
                || "DECOMMISSIONED".equalsIgnoreCase(vehicle.getStatus()))) {
            throw new InvalidVehicleStatusException(
                    "Cannot assign trip to vehicle in status: " + vehicle.getStatus());
        }
        vehicle.setCurrentTripBookingId(bookingId);
        return mapToResponse(repository.save(vehicle));
    }

    @Override
    @Transactional
    public VehicleTrackingResponse recordTracking(Long vehicleId, TrackingUpdateRequest request) {
        Vehicle vehicle = repository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

        String rawStatus = request.getTrackingStatus();
        String normalizedTrackingStatus = (rawStatus == null || rawStatus.isBlank())
                ? (vehicle.getCurrentTripBookingId() != null ? "EN_ROUTE" : "IDLE")
                : rawStatus.trim().toUpperCase();
        if (!VALID_TRACKING_STATUSES.contains(normalizedTrackingStatus)) {
            throw new InvalidVehicleStatusException("Unsupported tracking status: " + rawStatus);
        }

        Long tripId = request.getBookingId() != null ? request.getBookingId() : vehicle.getCurrentTripBookingId();
        String locationLabel = (request.getCurrentLocation() != null && !request.getCurrentLocation().isBlank())
                ? request.getCurrentLocation().trim()
                : vehicle.getCurrentLocation();

        VehicleTracking entry = VehicleTracking.builder()
                .vehicleId(vehicleId)
                .bookingId(tripId)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .currentLocation(locationLabel)
                .speedKmph(request.getSpeedKmph())
                .trackingStatus(normalizedTrackingStatus)
                .build();
        VehicleTracking savedEntry = trackingRepository.save(entry);

        vehicle.setLatitude(request.getLatitude());
        vehicle.setLongitude(request.getLongitude());
        if (locationLabel != null) {
            vehicle.setCurrentLocation(locationLabel);
        }
        vehicle.setLastTrackedAt(LocalDateTime.now());
        repository.save(vehicle);

        return mapTrackingToResponse(savedEntry);
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleTrackingResponse getLatestTracking(Long vehicleId) {
        if (!repository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle not found with id: " + vehicleId);
        }
        VehicleTracking latest = trackingRepository.findTopByVehicleIdOrderByRecordedAtDesc(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No tracking records found for vehicle id: " + vehicleId));
        return mapTrackingToResponse(latest);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleTrackingResponse> getTrackingHistory(Long vehicleId) {
        if (!repository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle not found with id: " + vehicleId);
        }
        return trackingRepository.findByVehicleIdOrderByRecordedAtDesc(vehicleId)
                .stream()
                .map(this::mapTrackingToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleTrackingResponse> getTrackingByTrip(Long bookingId) {
        return trackingRepository.findByBookingIdOrderByRecordedAtAsc(bookingId)
                .stream()
                .map(this::mapTrackingToResponse)
                .collect(Collectors.toList());
    }

    private String normalizeAndValidateStatus(String status) {
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new InvalidVehicleStatusException("Unsupported vehicle status: " + status);
        }
        return normalizedStatus;
    }

    private List<VehicleResponse> mapList(List<Vehicle> vehicles) {
        return vehicles.stream()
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
                .pricePerKm(vehicle.getPricePerKm())
                .assignedDriverId(vehicle.getAssignedDriverId())
                .currentTripBookingId(vehicle.getCurrentTripBookingId())
                .currentLocation(vehicle.getCurrentLocation())
                .latitude(vehicle.getLatitude())
                .longitude(vehicle.getLongitude())
                .lastTrackedAt(vehicle.getLastTrackedAt())
                .build();
    }

    private VehicleTrackingResponse mapTrackingToResponse(VehicleTracking tracking) {
        return VehicleTrackingResponse.builder()
                .id(tracking.getId())
                .vehicleId(tracking.getVehicleId())
                .bookingId(tracking.getBookingId())
                .latitude(tracking.getLatitude())
                .longitude(tracking.getLongitude())
                .currentLocation(tracking.getCurrentLocation())
                .speedKmph(tracking.getSpeedKmph())
                .trackingStatus(tracking.getTrackingStatus())
                .recordedAt(tracking.getRecordedAt())
                .build();
    }
}
