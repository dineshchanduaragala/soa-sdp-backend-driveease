package com.klef.soa.sdp.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.klef.soa.sdp.dto.VehicleResponse;

@FeignClient(name = "vehicle-service")
public interface VehicleClient {

	@GetMapping("/vehicle/display/{id}")
	 VehicleResponse getVehicleById(
	            @PathVariable("id") Long id);

}
