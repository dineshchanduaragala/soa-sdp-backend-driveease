package com.klef.soa.sdp.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleRequest {

    @NotBlank(message = "Vehicle number / plate is required")
    private String vehicleNumber;

    @NotBlank(message = "Vehicle name is required")
    private String name;

    @NotBlank(message = "Brand is required")
    private String brand;

    @NotBlank(message = "Model is required")
    private String model;

    @NotBlank(message = "Category is required (e.g. Sedan, SUV, Luxury, Electric)")
    private String category;

    @NotNull(message = "Daily rental price is required")
    @Positive(message = "Price must be greater than 0")
    private Double pricePerDay;

    private String status; // Default is AVAILABLE

    @NotBlank(message = "Depot/Hub location is required")
    private String location;

    @NotBlank(message = "Fuel type is required (Petrol, Diesel, Electric, Hybrid)")
    private String fuelType;

    @NotNull(message = "Seating capacity is required")
    @Min(value = 1, message = "Seating capacity must be at least 1")
    private Integer seatingCapacity;

    @Positive(message = "Price per km must be greater than 0")
    private Double pricePerKm;

    private Long assignedDriverId;

    private String currentLocation;
}