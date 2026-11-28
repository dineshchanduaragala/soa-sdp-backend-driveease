package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.klef.soa.sdp.dto.VehicleResponse;

@FeignClient(name = "vehicle-service", fallback = VehicleClient.VehicleClientFallback.class)
public interface VehicleClient {

    @GetMapping("/vehicle/display/{id}")
    VehicleResponse getVehicleById(@PathVariable("id") Long id);

    @PutMapping("/vehicle/updatestatus/{id}")
    VehicleResponse updateVehicleStatus(
            @RequestHeader("Authorization") String authorization,
            @PathVariable("id") Long id,
            @RequestParam("status") String status
    );

    @PutMapping("/vehicle/{id}/assign-trip")
    VehicleResponse assignTrip(
            @RequestHeader("Authorization") String authorization,
            @PathVariable("id") Long id,
            @RequestParam(value = "bookingId", required = false) Long bookingId
    );

    @Component
    class VehicleClientFallback implements VehicleClient {

        @Override
        public VehicleResponse getVehicleById(Long id) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Vehicle Service is unavailable; booking was not processed.");
        }

        @Override
        public VehicleResponse updateVehicleStatus(String authorization, Long id, String status) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Vehicle Service is unavailable; vehicle status was not updated.");
        }

        @Override
        public VehicleResponse assignTrip(String authorization, Long id, Long bookingId) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Vehicle Service is unavailable; trip assignment was not updated.");
        }
    }
}
