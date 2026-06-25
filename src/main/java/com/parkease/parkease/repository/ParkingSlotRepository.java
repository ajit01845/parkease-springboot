package com.parkease.parkease.repository;

import com.parkease.parkease.model.ParkingSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.List;
import java.util.Optional;

/**
 * PATCH: Added location-scoped and search queries for multi-location support.
 *
 * Admin creates: Location → Block → Floor → Slot
 * Each slot stores locationId (FK), block, floor columns.
 */
@Repository
public interface ParkingSlotRepository extends JpaRepository<ParkingSlot, Long> {

    // ── Existing queries (unchanged) ────────────────────────────────────────

    long countByStatus(String status);

    Optional<ParkingSlot> findBySlotNumber(String slotNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000")})
    @Query("SELECT s FROM ParkingSlot s WHERE s.slotNumber = :slotNumber")
    Optional<ParkingSlot> findBySlotNumberForUpdate(String slotNumber);

    List<ParkingSlot> findByStatus(String status);

    List<ParkingSlot> findAllByOrderBySlotNumberAsc();

    // ── NEW: location-scoped queries ────────────────────────────────────────

    /** All slots belonging to a specific location. */
    List<ParkingSlot> findByLocationId(Long locationId);

    /** Count of AVAILABLE slots for a specific location — used for map popup. */
    long countByLocationIdAndStatus(Long locationId, String status);

    /** Count of ALL slots for a specific location — used for totalSlots display. */
    long countByLocationId(Long locationId);

    /** All slots for a location filtered by status. */
    List<ParkingSlot> findByLocationIdAndStatus(Long locationId, String status);

    // ── NEW: admin hierarchy (Location → Block → Floor) ─────────────────────

    /** Distinct blocks within a location (for dropdowns). */
    @Query("SELECT DISTINCT s.block FROM ParkingSlot s WHERE s.locationId = :locationId AND s.block IS NOT NULL ORDER BY s.block")
    List<String> findDistinctBlocksByLocationId(@Param("locationId") Long locationId);

    /** Distinct floors within a location+block. */
    @Query("SELECT DISTINCT s.floor FROM ParkingSlot s WHERE s.locationId = :locationId AND s.block = :block AND s.floor IS NOT NULL ORDER BY s.floor")
    List<String> findDistinctFloorsByLocationIdAndBlock(@Param("locationId") Long locationId,
                                                        @Param("block") String block);

    // ── NEW: user search (location name / block / floor / slot number) ───────

    /**
     * Full-text style search for the user booking-page search bar.
     * Joins via locationId so results are driven by what's in the DB.
     */
    @Query("SELECT s FROM ParkingSlot s " +
           "WHERE LOWER(s.slotNumber) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "   OR LOWER(s.block)      LIKE LOWER(CONCAT('%', :q, '%')) " +
           "   OR LOWER(s.floor)      LIKE LOWER(CONCAT('%', :q, '%'))")
    List<ParkingSlot> searchByKeyword(@Param("q") String query);
}