package com.parkease.parkease.controller;

import com.parkease.parkease.dto.LocationDTO;
import com.parkease.parkease.dto.SlotDTO;
import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.CouponRepository;
import com.parkease.parkease.repository.ParkingLocationRepository;
import com.parkease.parkease.repository.ParkingSlotRepository;
import com.parkease.parkease.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/user")
public class BookingController {

    @Autowired private BookingService            bookingService;
    @Autowired private ParkingLocationRepository locationRepository;
    @Autowired private ParkingSlotRepository     slotRepository;
    @Autowired private CouponRepository          couponRepository;

    // ── GET booking page ──────────────────────────────────────────────────
    @GetMapping("/book-parking")
    public String bookingPage(HttpSession session, Model model,
                               @RequestParam(required = false) String error) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        model.addAttribute("user", user);

        // Slots from DB (admin-managed)
        List<ParkingSlot> slots = bookingService.getAllSlots();
        model.addAttribute("slots", slots);

        // ── PATCH: load ALL locations from DB; use first as "primary" for the
        //    single-location map header.  The JS /api/locations call below
        //    renders ALL of them as individual map markers.
        List<ParkingLocation> allLocations = locationRepository.findAllByOrderByLocationNameAsc();

        ParkingLocation location;
        if (!allLocations.isEmpty()) {
            location = allLocations.get(0);
        } else {
            // Absolute fallback — only if admin has created zero locations yet.
            location = new ParkingLocation("ParkEase", "Pune, Maharashtra", 18.5204, 73.8567);
        }
        // Live slot count
        location.setTotalSlots(slots.size());
        model.addAttribute("location",     location);
        model.addAttribute("allLocations", allLocations);  // for JS injection if needed

        // Active booking check
        Optional<ParkingBooking> activeBooking = bookingService.getActiveBooking(user);
        model.addAttribute("hasActiveBooking", activeBooking.isPresent());
        activeBooking.ifPresent(b -> model.addAttribute("activeBooking", b));

        // Monthly pass
        Optional<MonthlyPass> activePass = bookingService.getActivePass(user);
        model.addAttribute("activePass", activePass.orElse(null));

        model.addAttribute("today", LocalDate.now().toString());
        if (error != null) model.addAttribute("error", error);

        return "book-parking";
    }

    // ── POST booking ───────────────────────────────────────────────────────
    @PostMapping("/book-parking")
    public String processBooking(
            @RequestParam String bookingDate,
            @RequestParam String vehicleNumber,
            @RequestParam String startTime,
            @RequestParam String endTime,
            @RequestParam String slotNumber,
            @RequestParam(required = false) String couponCode,
            HttpSession session,
            RedirectAttributes ra) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        BookingService.BookingOutcome outcome = bookingService.createBooking(
                user, bookingDate, vehicleNumber, startTime, endTime, slotNumber, couponCode);

        if (!outcome.success) {
            return "redirect:/user/book-parking?error=" + encode(outcome.message);
        }

        if (outcome.monthlyPassApplied) {
            ra.addFlashAttribute("success", outcome.message);
            return "redirect:/user/my-bookings";
        }

        return "redirect:/user/payment/" + outcome.bookingId;
    }

    // ── JSON API: slot list (existing — for 8s polling) ───────────────────
    @GetMapping("/api/slots")
    @ResponseBody
    public List<SlotDTO> slotsApi(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return List.of();
        return bookingService.getAllSlotDTOs();
    }

    // ── PATCH: JSON API: location list with real-time available slot count ─
    // Called by the map JS (book-parking.html and parking-location.html)
    // to load ALL admin-created locations and place markers dynamically.
    // Response example:
    // [
    //   { "id":1, "locationName":"Baner",    "latitude":18.559, "longitude":73.789,
    //     "address":"Baner Road", "totalSlots":10, "availableSlots":7 },
    //   { "id":2, "locationName":"Hinjawadi","latitude":18.591, "longitude":73.738,
    //     "address":"Phase 1",    "totalSlots":8,  "availableSlots":5 }
    // ]
    @GetMapping("/api/locations")
    @ResponseBody
    public List<LocationDTO> locationsApi(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return List.of();

        return locationRepository.findAllByOrderByLocationNameAsc().stream()
                .map(loc -> {
                    int available = (int) slotRepository.countByLocationIdAndStatus(
                            loc.getId(), ParkingSlot.AVAILABLE);
                    return LocationDTO.from(loc, available);
                })
                .toList();
    }

    // ── PATCH: JSON API: search slots, blocks, floors, location names ──────
    // Powers the search bar on the user booking page.
    // Query params: ?q=Baner   or  ?q=A1   or  ?q=Floor+1
    @GetMapping("/api/search")
    @ResponseBody
    public Object searchApi(@RequestParam(defaultValue = "") String q,
                            HttpSession session) {
        if (session.getAttribute("loggedInUser") == null) return List.of();
        if (q.isBlank()) return List.of();

        // Search slots by slotNumber / block / floor
        List<ParkingSlot> matchedSlots = slotRepository.searchByKeyword(q.trim());

        // Search locations by name / address
        List<LocationDTO> matchedLocations = locationRepository.searchByKeyword(q.trim())
                .stream()
                .map(loc -> {
                    int av = (int) slotRepository.countByLocationIdAndStatus(
                            loc.getId(), ParkingSlot.AVAILABLE);
                    return LocationDTO.from(loc, av);
                })
                .toList();

        return new java.util.HashMap<String, Object>() {{
            put("slots",     matchedSlots.stream().map(SlotDTO::from).toList());
            put("locations", matchedLocations);
        }};
    }

    // ── JSON API: validate coupon for discount calculation ──────────────────
    // Called by JavaScript on book-parking.html when user clicks "Apply" button
    // or presses Enter in the coupon input field.
    // Query params: ?code=PARK20&amount=100
    // Response: { "valid": true/false, "message": "...", "description": "...", "discountAmt": 20 }
    @GetMapping("/validate-coupon")
    @ResponseBody
    public Map<String, Object> validateCoupon(
            @RequestParam String code,
            @RequestParam Double amount,
            HttpSession session) {
        
        User user = (User) session.getAttribute("loggedInUser");
        Map<String, Object> response = new HashMap<>();
        
        if (user == null) {
            response.put("valid", false);
            response.put("message", "Please log in to apply coupons.");
            return response;
        }
        
        if (code == null || code.isBlank()) {
            response.put("valid", false);
            response.put("message", "Please enter a coupon code.");
            return response;
        }
        
        if (amount == null || amount <= 0) {
            response.put("valid", false);
            response.put("message", "Invalid amount. Please check your booking details.");
            return response;
        }
        
        // Look up coupon
        Optional<Coupon> couponOpt = couponRepository.findByCode(code.toUpperCase().trim());
        
        if (couponOpt.isEmpty()) {
            response.put("valid", false);
            response.put("message", "Coupon code '" + code + "' not found.");
            return response;
        }
        
        Coupon coupon = couponOpt.get();
        
        // Validate coupon
        if (coupon.getIsActive() == null || !coupon.getIsActive()) {
            response.put("valid", false);
            response.put("message", "Coupon is no longer active.");
            return response;
        }
        
        if (coupon.isExpired()) {
            if (coupon.getUsedCount() >= coupon.getMaxUsageCount()) {
                response.put("valid", false);
                response.put("message", "Coupon usage limit has been reached.");
            } else {
                response.put("valid", false);
                response.put("message", "Coupon has expired.");
            }
            return response;
        }
        
        // Calculate discount
        double discount = 0.0;
        if (coupon.getDiscountPercentage() != null && coupon.getDiscountPercentage() > 0) {
            discount = amount * (coupon.getDiscountPercentage() / 100.0);
        } else if (coupon.getDiscountAmount() != null && coupon.getDiscountAmount().doubleValue() > 0) {
            discount = coupon.getDiscountAmount().doubleValue();
        }
        
        // Ensure discount doesn't exceed amount
        discount = Math.min(discount, amount);
        
        // Success response
        response.put("valid", true);
        response.put("message", "Coupon applied successfully!");
        response.put("description", coupon.getDescription());
        response.put("discountAmt", discount);
        
        return response;
    }

    private String encode(String value) {
        if (value == null) value = "Booking could not be completed.";
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}