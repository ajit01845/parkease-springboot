package com.parkease.parkease.controller;

import com.parkease.parkease.model.BookingStatus;
import com.parkease.parkease.model.ParkingBooking;
import com.parkease.parkease.model.ParkingLocation;
import com.parkease.parkease.model.ParkingSlot;
import com.parkease.parkease.model.User;
import com.parkease.parkease.repository.ParkingBookingRepository;
import com.parkease.parkease.repository.ParkingLocationRepository;
import com.parkease.parkease.repository.ParkingSlotRepository;
import com.parkease.parkease.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * PATCH: Completely removed ALL hardcoded location constants.
 *
 * Before:  static final LOC_NAME, LOC_LAT, LOC_LNG — single hard-wired location.
 * After:   Loads ALL ParkingLocation rows from the DB; computes per-location
 *          available/total slot counts live.
 *
 * The template (parking-location.html) is updated to iterate over `locations`
 * and render one map marker per row.  When the admin adds a new location via
 * /admin/location/add, it appears immediately on this map — no restart needed.
 */
@Controller
@RequestMapping("/user")
public class ParkingLocationController {

    @Autowired private ParkingBookingRepository bookingRepository;
    @Autowired private ParkingLocationRepository locationRepository;
    @Autowired private ParkingSlotRepository     slotRepository;
    @Autowired private BookingService            bookingService;

    @GetMapping("/parking-location")
    public String parking(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // ── Load all admin-created locations from DB ─────────────────────────
        List<ParkingLocation> locations = locationRepository.findAllByOrderByLocationNameAsc();

        // ── For each location, compute live available + total slot counts ─────
        // Today's booked slot numbers (all locations share the same slot pool
        // until slots are assigned per-location; for per-location counts we
        // rely on slotRepository.countByLocationId* when locationId is set).
        List<ParkingBooking> activeBookings = bookingRepository
                .findByBookingDateAndStatusNot(LocalDate.now(), BookingStatus.CANCELLED);
        List<String> bookedSlotNumbers = activeBookings.stream()
                .map(ParkingBooking::getSlotNumber)
                .collect(Collectors.toList());

        for (ParkingLocation loc : locations) {
            long total     = slotRepository.countByLocationId(loc.getId());
            long available = slotRepository.countByLocationIdAndStatus(loc.getId(), ParkingSlot.AVAILABLE);
            loc.setTotalSlots((int) total);
            loc.setAvailableSlots((int) available);
        }

        // ── Also expose the full slot list (for the slot grid on this page) ──
        List<ParkingSlot> allSlots = bookingService.getAllSlots();
        List<String> allSlotNumbers = allSlots.stream()
                .map(ParkingSlot::getSlotNumber)
                .collect(Collectors.toList());

        int totalSlots    = allSlots.size();
        int availableCount = (int) allSlots.stream()
                .filter(s -> ParkingSlot.AVAILABLE.equals(s.getStatus()))
                .count();

        // ── Model ─────────────────────────────────────────────────────────────
        model.addAttribute("user",           user);
        model.addAttribute("locations",      locations);       // list for map markers
        model.addAttribute("allSlots",       allSlotNumbers);
        model.addAttribute("bookedSlots",    bookedSlotNumbers);
        model.addAttribute("totalSlots",     totalSlots);
        model.addAttribute("availableSlots", availableCount);

        // Backwards-compat: expose the first location's fields so any
        // template snippet that still uses ${locationName} / ${latitude}
        // doesn't break.  These are only fallbacks — the map JS uses `locations`.
        if (!locations.isEmpty()) {
            ParkingLocation first = locations.get(0);
            model.addAttribute("locationName",    first.getLocationName());
            model.addAttribute("locationAddress", first.getAddress());
            model.addAttribute("latitude",        first.getLatitude());
            model.addAttribute("longitude",       first.getLongitude());
        } else {
            model.addAttribute("locationName",    "ParkEase");
            model.addAttribute("locationAddress", "Pune, Maharashtra");
            model.addAttribute("latitude",        18.5204);
            model.addAttribute("longitude",       73.8567);
        }

        return "parking-location";
    }
}