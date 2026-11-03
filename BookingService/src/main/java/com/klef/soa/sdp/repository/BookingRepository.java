package com.klef.soa.sdp.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;

import com.klef.soa.sdp.entity.Booking;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserId(Long userId);

    List<Booking> findByVehicleId(Long vehicleId);

    List<Booking> findByStatus(String status);

    List<Booking> findByVehicleIdAndStatus(Long vehicleId, String status);

    List<Booking> findByVehicleIdAndStatusIn(Long vehicleId, Collection<String> statuses);

    @Query("select distinct booking.vehicleId from Booking booking")
    List<Long> findDistinctVehicleIds();

    List<Booking> findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
            Long vehicleId,
            LocalDate endDate,
            LocalDate startDate);
}
