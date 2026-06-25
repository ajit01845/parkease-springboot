package com.parkease.parkease.model;

import jakarta.persistence.*;

/**
 * Each row = one admin-created parking location (Baner, Hinjawadi, Nigdi …).
 * The admin enters: locationName, address, latitude, longitude.
 * Slots belong to a location via ParkingSlot.locationId FK.
 *
 * PATCH NOTES (dynamic map requirement):
 *  - Supports multiple rows (one per admin-created location).
 *  - Added `availableSlots` transient field so controllers can set it
 *    without a DB column.
 *  - Removed the old single-location defaultLot() helper — callers that
 *    still need a fallback should use `new ParkingLocation()` and guard
 *    against null.
 */
@Entity
@Table(name = "parking_location")
public class ParkingLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String locationName;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    /** Computed from slot count — kept in DB so totalSlots shows on the list. */
    private Integer totalSlots = 0;

    @Column(nullable = false)
    private Boolean active = true;

    /**
     * Not persisted — set by the controller each request from the live
     * AVAILABLE-slot count so the map popup shows real-time availability.
     */
    @Transient
    private Integer availableSlots = 0;

    // ── Constructors ────────────────────────────────────────────────────────

    public ParkingLocation() {}

    public ParkingLocation(String locationName, String address,
                           Double latitude, Double longitude) {
        this.locationName = locationName;
        this.address      = address;
        this.latitude     = latitude;
        this.longitude    = longitude;
        this.totalSlots   = 0;
    }

    // ── Getters & Setters ───────────────────────────────────────────────────

    public Long    getId()                        { return id; }

    public String  getLocationName()              { return locationName; }
    public void    setLocationName(String v)      { this.locationName = v; }

    public String  getAddress()                   { return address; }
    public void    setAddress(String v)           { this.address = v; }

    public Double  getLatitude()                  { return latitude; }
    public void    setLatitude(Double v)          { this.latitude = v; }

    public Double  getLongitude()                 { return longitude; }
    public void    setLongitude(Double v)         { this.longitude = v; }

    public Integer getTotalSlots()                { return totalSlots != null ? totalSlots : 0; }
    public void    setTotalSlots(Integer v)       { this.totalSlots = v; }

    public Boolean getActive()                    { return active; }
    public void    setActive(Boolean v)           { this.active = v; }

    public Integer getAvailableSlots()            { return availableSlots != null ? availableSlots : 0; }
    public void    setAvailableSlots(Integer v)   { this.availableSlots = v; }
}