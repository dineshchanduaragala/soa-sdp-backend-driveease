package com.klef.soa.sdp.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TripCostResponse {

    private Long vehicleId;
    private String source;
    private String destination;
    private long days;
    private Integer noOfPassengers;
    private Double distanceKm;
    private Double baseRentalCost;
    private Double distanceCost;
    private Double passengerSurcharge;
    private Double totalCost;
}
