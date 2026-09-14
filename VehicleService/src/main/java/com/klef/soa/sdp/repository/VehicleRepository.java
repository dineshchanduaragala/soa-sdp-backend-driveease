package com.klef.soa.sdp.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.klef.soa.sdp.entity.Vehicle;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    List<Vehicle> findByStatus(String status);

    List<Vehicle> findByCategory(String category);

    List<Vehicle> findByLocation(String location);

    List<Vehicle> findByFuelType(String fuelType);
}
