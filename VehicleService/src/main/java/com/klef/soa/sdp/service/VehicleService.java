package com.klef.soa.sdp.service;

import java.util.List;

import com.klef.soa.sdp.dto.VehicleRequest;
import com.klef.soa.sdp.dto.VehicleResponse;

public interface VehicleService {

    VehicleResponse saveVehicle(VehicleRequest request);

    List<VehicleResponse> getAllVehicles();

    VehicleResponse getVehicleById(Long id);

    VehicleResponse updateVehicle(Long id, VehicleRequest request);

    void deleteVehicle(Long id);

    VehicleResponse updateVehicleStatus(Long id, String status);

    boolean checkAvailability(Long id);

    List<VehicleResponse> getVehiclesByStatus(String status);
}

