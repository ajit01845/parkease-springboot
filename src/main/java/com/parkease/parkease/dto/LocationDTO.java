package com.parkease.parkease.dto;

import com.parkease.parkease.model.ParkingLocation;

/**
 * Lightweight DTO returned by GET /user/api/locations.
 * Used by the booking-page and parking-location JS to render
 * dynamic map markers from DB without a full page reload.
 *
 * NEW — required for the dynamic map system.
 */
public class LocationDTO {

    public Long   id;
    public String locationName;
    public String address;
    public Double latitude;
    public Double longitude;
    public int    totalSlots;
    public int    availableSlots;

    /** Factory: build DTO from entity + live available count. */
    public static LocationDTO from(ParkingLocation loc, int availableSlots) {
        LocationDTO dto   = new LocationDTO();
        dto.id            = loc.getId();
        dto.locationName  = loc.getLocationName();
        dto.address       = loc.getAddress();
        dto.latitude      = loc.getLatitude();
        dto.longitude     = loc.getLongitude();
        dto.totalSlots    = loc.getTotalSlots() != null ? loc.getTotalSlots() : 0;
        dto.availableSlots = availableSlots;
        return dto;
    }
}