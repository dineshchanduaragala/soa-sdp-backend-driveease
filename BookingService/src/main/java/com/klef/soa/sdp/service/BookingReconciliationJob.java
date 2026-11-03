package com.klef.soa.sdp.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class BookingReconciliationJob {

    private final BookingService bookingService;

    @Scheduled(
            initialDelayString = "${booking.vehicle-status-reconciliation-initial-delay:60000}",
            fixedDelayString = "${booking.vehicle-status-reconciliation-delay:60000}")
    public void reconcileVehicleStatuses() {
        bookingService.reconcileVehicleStatuses();
    }
}
