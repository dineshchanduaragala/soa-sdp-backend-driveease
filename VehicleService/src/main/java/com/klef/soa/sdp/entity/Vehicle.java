package com.klef.soa.sdp.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "vehicles")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String vehicleNumber; // e.g. AP39-AB-1234

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String brand;

    @Column(nullable = false)
    private String model;

    @Column(nullable = false)
    private String category; // e.g. Sedan, SUV, Luxury, Electric

    @Column(nullable = false)
    private Double pricePerDay;

    @Column(nullable = false)
    private String status; // AVAILABLE, RENTED, MAINTENANCE

    @Column(nullable = false)
    private String location; // e.g. Airport Hub, Downtown

    @Column(nullable = false)
    private String fuelType; // Petrol, Diesel, Electric, Hybrid

    @Column(nullable = false)
    private Integer seatingCapacity;

    private Double pricePerKm;

    private Long assignedDriverId;

    private Long currentTripBookingId;

    private String currentLocation;

    private Double latitude;

    private Double longitude;

    private LocalDateTime lastTrackedAt;
}