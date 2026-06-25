package com.parkease.parkease.dto;

import com.parkease.parkease.model.ParkingSlot;

/**
 * Lightweight DTO returned by GET /user/api/slots.
 * Used by the booking page JS to refresh slot status without a full page reload.
 *
 * FIX: This class was missing entirely — BookingService and BookingController both
 * imported it, causing a compilation error that prevented the application from starting.
 */
public class SlotDTO {

    public Long    id;
    public String  slotNumber;
    public String  status;      // AVAILABLE / BOOKED / OCCUPIED / MAINTENANCE
    public String  zone;
    public String  type;
    public boolean evCharging;
    public boolean selectable;  // true only when status == AVAILABLE

    /** Factory method: create DTO from the JPA entity. */
    public static SlotDTO from(ParkingSlot slot) {
        SlotDTO dto = new SlotDTO();
        dto.id         = slot.getId();
        dto.slotNumber = slot.getSlotNumber();
        dto.status     = slot.getStatus();
        dto.zone       = slot.getZone();
        dto.type       = slot.getType();
        dto.evCharging = slot.isEvCharging();
        dto.selectable = slot.isSelectable();   // delegates to ParkingSlot.isSelectable()
        return dto;
    }
}