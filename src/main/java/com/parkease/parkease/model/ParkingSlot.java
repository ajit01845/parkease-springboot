package com.parkease.parkease.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * PATCH: Added three new columns to support the admin hierarchy:
 *   Location → Block → Floor → Slot
 *
 *   locationId  – FK to parking_location.id  (nullable for backwards compatibility)
 *   block       – e.g. "A", "B", "North"
 *   floor       – e.g. "G", "1", "2", "B1"
 *
 * Existing rows without these columns will have NULL values, which is fine —
 * they are treated as unassigned slots belonging to no specific location,
 * so they will NOT appear on per-location slot counts until re-assigned.
 *
 * Run this migration if needed:
 *   ALTER TABLE parking_slot ADD COLUMN location_id BIGINT NULL;
 *   ALTER TABLE parking_slot ADD COLUMN block VARCHAR(50) NULL;
 *   ALTER TABLE parking_slot ADD COLUMN floor VARCHAR(50) NULL;
 *   ALTER TABLE parking_slot ADD CONSTRAINT fk_slot_location
 *       FOREIGN KEY (location_id) REFERENCES parking_location(id) ON DELETE SET NULL;
 */
@Entity
@Table(name = "parking_slot")
public class ParkingSlot {

    // ── Canonical slot status values ────────────────────────────────────────
    public static final String AVAILABLE   = "AVAILABLE";
    public static final String BOOKED      = "BOOKED";
    public static final String OCCUPIED    = "OCCUPIED";
    public static final String MAINTENANCE = "MAINTENANCE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slot_number", unique = true, nullable = false)
    private String slotNumber;

    @Column(name = "status")
    private String status = AVAILABLE;

    @Column(name = "slot_type")
    private String slotType = "CAR";

    @Column(name = "zone")
    private String zone;

    @Column(name = "type")
    private String type;

    @Column(name = "ev_charging")
    private boolean evCharging;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * NEW — FK to parking_location.id.
     * Nullable so old slots without an assignment are unaffected.
     * Admin assigns a location when creating a slot (or can update later).
     */
    @Column(name = "location_id")
    private Long locationId;

    /**
     * NEW — block within the location (e.g. "A", "B", "North Wing").
     * Used for the admin hierarchy and the user search bar.
     */
    @Column(name = "block", length = 50)
    private String block;

    /**
     * NEW — floor within the block (e.g. "G", "1", "2", "B1").
     * Used for the admin hierarchy and the user search bar.
     */
    @Column(name = "floor", length = 50)
    private String floor;

    // ── Lifecycle ───────────────────────────────────────────────────────────

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    /** Returns true if a user is allowed to select/book this slot right now. */
    public boolean isSelectable() { return AVAILABLE.equals(this.status); }

    // ── Getters & Setters ───────────────────────────────────────────────────

    public Long          getId()                      { return id; }
    public void          setId(Long id)               { this.id = id; }

    public String        getSlotNumber()              { return slotNumber; }
    public void          setSlotNumber(String v)      { this.slotNumber = v; }

    public String        getStatus()                  { return status; }
    public void          setStatus(String v)          { this.status = v; }

    public String        getSlotType()                { return slotType; }
    public void          setSlotType(String v)        { this.slotType = v; }

    public String        getZone()                    { return zone; }
    public void          setZone(String v)            { this.zone = v; }

    public String        getType()                    { return type; }
    public void          setType(String v)            { this.type = v; }

    public boolean       isEvCharging()               { return evCharging; }
    public void          setEvCharging(boolean v)     { this.evCharging = v; }

    public LocalDateTime getUpdatedAt()               { return updatedAt; }
    public void          setUpdatedAt(LocalDateTime v){ this.updatedAt = v; }

    public Long          getLocationId()              { return locationId; }
    public void          setLocationId(Long v)        { this.locationId = v; }

    public String        getBlock()                   { return block; }
    public void          setBlock(String v)           { this.block = v; }

    public String        getFloor()                   { return floor; }
    public void          setFloor(String v)           { this.floor = v; }
}