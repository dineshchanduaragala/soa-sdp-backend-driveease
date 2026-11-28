package com.klef.soa.sdp.dto;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VehicleResponse {

    private Long id;
    private String vehicleNumber;
    private String name;
    private String brand;
    private String model;
    private String category;
    private Double pricePerDay;
    private String status;
    private String location;
    private String fuelType;
    private Integer seatingCapacity;
    private Double pricePerKm;
    private Long assignedDriverId;
    private Long currentTripBookingId;
    private String currentLocation;
    private Double latitude;
    private Double longitude;
}
