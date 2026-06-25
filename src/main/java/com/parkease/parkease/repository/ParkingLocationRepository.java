package com.parkease.parkease.repository;

import com.parkease.parkease.model.ParkingLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * PATCH: Extended to support multiple admin-created locations.
 *
 * Admin creates: locationName + address + latitude + longitude
 * → saved here → appears immediately on map + booking page (no restart).
 */
@Repository
public interface ParkingLocationRepository extends JpaRepository<ParkingLocation, Long> {

    /** Find by exact location name (case-insensitive) — used for duplicate check. */
    Optional<ParkingLocation> findByLocationNameIgnoreCase(String locationName);

    /** Search locations by name or address keyword — powers the search bar. */
    @Query("SELECT l FROM ParkingLocation l WHERE " +
           "LOWER(l.locationName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(l.address)      LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<ParkingLocation> searchByKeyword(@Param("keyword") String keyword);

    /** Return all locations ordered by name — used to populate the map. */
    List<ParkingLocation> findAllByOrderByLocationNameAsc();
}