package com.klef.soa.sdp.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.klef.soa.sdp.entity.VehicleTracking;

@Repository
public interface VehicleTrackingRepository extends JpaRepository<VehicleTracking, Long> {

    List<VehicleTracking> findByVehicleIdOrderByRecordedAtDesc(Long vehicleId);

    Optional<VehicleTracking> findTopByVehicleIdOrderByRecordedAtDesc(Long vehicleId);

    List<VehicleTracking> findByBookingIdOrderByRecordedAtAsc(Long bookingId);
}
