package com.klef.soa.sdp.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingUpdateRequest {

    private Long userId;

    @NotNull(message = "Vehicle ID is required")
    private Long vehicleId;

    private String source;

    private String destination;

    @Min(value = 1, message = "Number of passengers must be at least 1")
    private Integer noOfPassengers;

    @Positive(message = "Distance in km must be greater than 0")
    private Double distanceKm;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    public BookingUpdateRequest(Long userId, Long vehicleId, LocalDate startDate, LocalDate endDate) {
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
