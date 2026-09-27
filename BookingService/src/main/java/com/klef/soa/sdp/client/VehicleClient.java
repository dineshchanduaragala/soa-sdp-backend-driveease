package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.exception.BookingException;

@FeignClient(name = "vehicle-service", fallback = VehicleClient.VehicleClientFallback.class)
public interface VehicleClient {

    @GetMapping("/vehicle/display/{id}")
    VehicleResponse getVehicleById(@PathVariable("id") Long id);

    @PutMapping("/vehicle/updatestatus/{id}")
    VehicleResponse updateVehicleStatus(
            @PathVariable("id") Long id,
            @RequestParam("status") String status
    );

    @Component
    class VehicleClientFallback implements VehicleClient {

        @Override
        public VehicleResponse getVehicleById(Long id) {
            System.err.println("Circuit Breaker Fallback: Vehicle Service unreachable for getVehicleById(" + id + ")");
            throw new BookingException("Vehicle Service is temporarily unavailable (Circuit Breaker Active). Please try again later.");
        }

        @Override
        public VehicleResponse updateVehicleStatus(Long id, String status) {
            System.err.println("Circuit Breaker Fallback: Vehicle Service unreachable for updateVehicleStatus(" + id + ", " + status + ")");
            VehicleResponse fallback = new VehicleResponse();
            fallback.setId(id);
            fallback.setStatus("STATUS_UPDATE_PENDING");
            return fallback;
        }
    }
}

