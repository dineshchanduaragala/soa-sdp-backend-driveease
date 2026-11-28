package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.klef.soa.sdp.dto.VehicleResponse;
import com.klef.soa.sdp.exception.BookingException;
import com.klef.soa.sdp.exception.DownstreamServiceException;
import com.klef.soa.sdp.exception.ResourceNotFoundException;

@FeignClient(name = "vehicle-service", fallbackFactory = VehicleClient.VehicleClientFallbackFactory.class)
public interface VehicleClient {

    @GetMapping("/vehicle/display/{id}")
    VehicleResponse getVehicleById(@PathVariable("id") Long id);

    @PutMapping("/vehicle/updatestatus/{id}")
    VehicleResponse updateVehicleStatus(
            @PathVariable("id") Long id,
            @RequestParam("status") String status
    );

    @PutMapping("/vehicle/{id}/assign-trip")
    VehicleResponse assignTrip(
            @PathVariable("id") Long id,
            @RequestParam(value = "bookingId", required = false) Long bookingId
    );

    @Component
    class VehicleClientFallbackFactory implements FallbackFactory<VehicleClient> {

        @Override
        public VehicleClient create(Throwable cause) {
            return new VehicleClient() {
                @Override
                public VehicleResponse getVehicleById(Long id) {
                    rethrowClientError(cause);
                    throw new DownstreamServiceException(
                            "Vehicle Service is unavailable; booking was not processed.");
                }

                @Override
                public VehicleResponse updateVehicleStatus(Long id, String status) {
                    rethrowClientError(cause);
                    throw new DownstreamServiceException(
                            "Vehicle Service is unavailable; vehicle status was not updated.");
                }

                @Override
                public VehicleResponse assignTrip(Long id, Long bookingId) {
                    rethrowClientError(cause);
                    throw new DownstreamServiceException(
                            "Vehicle Service is unavailable; trip assignment was not updated.");
                }
            };
        }

        private void rethrowClientError(Throwable cause) {
            if (cause instanceof ResourceNotFoundException
                    || cause instanceof BookingException
                    || cause instanceof AccessDeniedException) {
                throw (RuntimeException) cause;
            }
        }
    }
}
