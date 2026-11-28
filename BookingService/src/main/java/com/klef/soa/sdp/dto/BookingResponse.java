package com.klef.soa.sdp.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingResponse {

    private Long id;
    private Long userId;
    private Long vehicleId;
    private Long assignedDriverId;
    private String source;
    private String destination;
    private Integer noOfPassengers;
    private Double distanceKm;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private Double totalAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
