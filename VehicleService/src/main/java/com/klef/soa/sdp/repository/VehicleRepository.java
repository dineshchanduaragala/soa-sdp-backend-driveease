package com.klef.soa.sdp.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.klef.soa.sdp.entity.Vehicle;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Optional<Vehicle> findByVehicleNumber(String vehicleNumber);

    boolean existsByVehicleNumber(String vehicleNumber);

    List<Vehicle> findByStatus(String status);

    List<Vehicle> findByCategory(String category);

    List<Vehicle> findByLocation(String location);

    List<Vehicle> findByFuelType(String fuelType);

    List<Vehicle> findByAssignedDriverId(Long assignedDriverId);

    List<Vehicle> findByCurrentTripBookingId(Long currentTripBookingId);
}
