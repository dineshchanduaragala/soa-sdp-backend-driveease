package com.klef.soa.sdp.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VehicleTrackingResponse {

    private Long id;
    private Long vehicleId;
    private Long bookingId;
    private Double latitude;
    private Double longitude;
    private String currentLocation;
    private Double speedKmph;
    private String trackingStatus;
    private LocalDateTime recordedAt;
}
