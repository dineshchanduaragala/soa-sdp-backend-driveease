package com.klef.soa.sdp.service;

import java.util.List;

import com.klef.soa.sdp.dto.TrackingUpdateRequest;
import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.dto.VehicleTrackingResponse;

public interface VehicleService {

    VehicleResponse saveVehicle(VehicleRequest request);

    List<VehicleResponse> getAllVehicles();

    VehicleResponse getVehicleById(Long id);

    VehicleResponse updateVehicle(Long id, VehicleRequest request);

    void deleteVehicle(Long id);

    VehicleResponse updateVehicleStatus(Long id, String status);

    boolean checkAvailability(Long id);

    List<VehicleResponse> getVehiclesByStatus(String status);

    List<VehicleResponse> getVehiclesByCategory(String category);

    List<VehicleResponse> getVehiclesByLocation(String location);

    List<VehicleResponse> getVehiclesByFuelType(String fuelType);

    VehicleResponse assignDriver(Long vehicleId, Long driverId);

    VehicleResponse unassignDriver(Long vehicleId);

    List<VehicleResponse> getVehiclesByDriver(Long driverId);

    VehicleResponse assignTrip(Long vehicleId, Long bookingId);

    VehicleTrackingResponse recordTracking(Long vehicleId, TrackingUpdateRequest request);

    VehicleTrackingResponse getLatestTracking(Long vehicleId);

    List<VehicleTrackingResponse> getTrackingHistory(Long vehicleId);

    List<VehicleTrackingResponse> getTrackingByTrip(Long bookingId);
}

