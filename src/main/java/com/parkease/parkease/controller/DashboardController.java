package com.parkease.parkease.controller;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import com.parkease.parkease.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    @Autowired private ParkingBookingRepository bookingRepository;
    @Autowired private UserRepository           userRepository;
    @Autowired private MonthlyPassRepository    passRepository;
    @Autowired private PaymentRepository        paymentRepository;
    @Autowired private BookingService           bookingService;

    // FIX: Removed the hardcoded `ALL_SLOTS = ["S1"..."S20"]` list.
    // The admin can add/remove/rename slots from the database at any time,
    // so this list was always stale. All slot data is now fetched from DB via
    // BookingService, which reads from ParkingSlotRepository.

    private ParkingLocation getLocation() {
        ParkingLocation loc = new ParkingLocation();
        loc.setLocationName("ParkEase - Main Parking Zone");
        loc.setAddress("Sector 12, Near City Mall, Mumbai, MH 400001");
        loc.setLatitude(19.0760);
        loc.setLongitude(72.8777);
        // FIX: totalSlots set dynamically below, not hardcoded
        return loc;
    }

    // ════════════════════════════════════════════════════════
    //  DASHBOARD  →  /user/dashboard
    // ════════════════════════════════════════════════════════
    @GetMapping("/user/dashboard")
    public String dashboard(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        long totalBookings   = bookingRepository.countByUser(user);
        long activeBookings  = bookingRepository.countByUserAndStatus(user, BookingStatus.ACTIVE);
        long bookedCount     = bookingRepository.countByUserAndStatus(user, BookingStatus.BOOKED);
        long completedCount  = bookingRepository.countByUserAndStatus(user, BookingStatus.COMPLETED);
        long cancelledCount  = bookingRepository.countByUserAndStatus(user, BookingStatus.CANCELLED);

        // Recent 5 bookings
        List<ParkingBooking> recentBookings = bookingRepository
            .findByUserOrderByCreatedAtDesc(user)
            .stream().limit(5).collect(Collectors.toList());

        // FIX: allSlots and slot counts now come from the DB (admin-managed),
        // not a frozen S1–S20 list. Slots added or removed by admin appear here immediately.
        List<ParkingSlot> dbSlots   = bookingService.getAllSlots();
        List<String> allSlots       = dbSlots.stream()
                                             .map(ParkingSlot::getSlotNumber)
                                             .collect(Collectors.toList());
        long totalSlots             = dbSlots.size();

        // Today's booked slot numbers (any status except CANCELLED)
        List<String> bookedSlots = bookingRepository
            .findByBookingDateAndStatusNot(LocalDate.now(), BookingStatus.CANCELLED)
            .stream().map(ParkingBooking::getSlotNumber).collect(Collectors.toList());

        // Available = total DB slots minus those with an active booking today
        long availableSlots = totalSlots - bookedSlots.size();

        // Active monthly pass
        Optional<MonthlyPass> activePass = passRepository
            .findByUserOrderByCreatedAtDesc(user).stream()
            .filter(p -> "ACTIVE".equals(p.getStatus())).findFirst();

        ParkingLocation location = getLocation();
        location.setTotalSlots((int) totalSlots);  // dynamic, not hardcoded 20

        model.addAttribute("user",           user);
        model.addAttribute("totalBookings",  totalBookings);
        model.addAttribute("activeBookings", activeBookings);
        model.addAttribute("bookedCount",    bookedCount);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("cancelledCount", cancelledCount);
        model.addAttribute("recentBookings", recentBookings);
        model.addAttribute("allSlots",       allSlots);       // DB-driven
        model.addAttribute("bookedSlots",    bookedSlots);
        model.addAttribute("totalSlots",     totalSlots);     // DB-driven
        model.addAttribute("availableSlots", availableSlots); // DB-driven
        model.addAttribute("location",       location);
        model.addAttribute("activePass",     activePass.orElse(null));
        model.addAttribute("totalSpent",     totalBookings * 80);

        return "dashboard";
    }

    // ════════════════════════════════════════════════════════
    //  PROFILE  →  GET /user/profile
    // ════════════════════════════════════════════════════════
    @GetMapping("/user/profile")
    public String profile(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        List<ParkingBooking> allBookings =
            bookingRepository.findByUserOrderByCreatedAtDesc(user);

        long totalBookings   = allBookings.size();
        long activeBookings  = allBookings.stream()
            .filter(b -> b.getStatus() == BookingStatus.ACTIVE || b.getStatus() == BookingStatus.BOOKED).count();
        long completedCount  = allBookings.stream()
            .filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();

        Optional<MonthlyPass> activePass = passRepository
            .findByUserOrderByCreatedAtDesc(user).stream()
            .filter(p -> "ACTIVE".equals(p.getStatus())).findFirst();

        model.addAttribute("user",           user);
        model.addAttribute("allBookings",    allBookings);
        model.addAttribute("totalBookings",  totalBookings);
        model.addAttribute("activeBookings", activeBookings);
        model.addAttribute("completedCount", completedCount);
        model.addAttribute("activePass",     activePass.orElse(null));
        model.addAttribute("totalSpent",     totalBookings * 80);

        return "profile";
    }

    // ════════════════════════════════════════════════════════
    //  UPDATE PROFILE  →  POST /user/profile/update
    // ════════════════════════════════════════════════════════
    @PostMapping("/user/profile/update")
    public String updateProfile(
            @RequestParam String name,
            @RequestParam(required = false) String mobile,
            @RequestParam(required = false) String vehicleNumber,
            @RequestParam(required = false) String vehicleType,
            @RequestParam(required = false) String vehicleModel,
            @RequestParam(required = false) String vehicleColor,
            @RequestParam(value = "profilePhoto", required = false) MultipartFile photo,
            HttpSession session,
            RedirectAttributes ra) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        user.setName(name.trim());
        if (mobile != null && !mobile.isBlank()) user.setMobile(mobile.trim());
        if (vehicleNumber != null && !vehicleNumber.isBlank())
            user.setVehicleNumber(vehicleNumber.trim().toUpperCase());
        if (vehicleType  != null) user.setVehicleType(vehicleType);
        if (vehicleModel != null && !vehicleModel.isBlank()) user.setVehicleModel(vehicleModel.trim());
        if (vehicleColor != null && !vehicleColor.isBlank()) user.setVehicleColor(vehicleColor.trim());

        if (photo != null && !photo.isEmpty()) {
            try {
                String dir = "src/main/resources/static/uploads/profiles/";
                Files.createDirectories(Paths.get(dir));
                String fileName = "user_" + user.getId() + "_" + System.currentTimeMillis()
                    + "_" + photo.getOriginalFilename();
                Files.write(Paths.get(dir + fileName), photo.getBytes());
                user.setProfilePhoto("/uploads/profiles/" + fileName);
            } catch (IOException e) {
                // ignore photo error
            }
        }

        userRepository.save(user);
        session.setAttribute("loggedInUser", user);
        ra.addFlashAttribute("success", "Profile updated successfully!");
        return "redirect:/user/profile";
    }

    // ════════════════════════════════════════════════════════
    //  MY BOOKINGS  →  GET /user/my-bookings
    // ════════════════════════════════════════════════════════
    @GetMapping("/user/my-bookings")
    public String myBookings(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        List<ParkingBooking> bookings = bookingRepository.findByUserOrderByCreatedAtDesc(user);

        long active    = bookings.stream().filter(b -> b.getStatus() == BookingStatus.ACTIVE || b.getStatus() == BookingStatus.BOOKED || b.getStatus() == BookingStatus.PENDING_PAYMENT).count();
        long pending   = bookings.stream().filter(b -> b.getStatus() == BookingStatus.PENDING_PAYMENT).count();
        long cancelled = bookings.stream().filter(b -> b.getStatus() == BookingStatus.CANCELLED).count();
        long completed = bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();

        model.addAttribute("user",      user);
        model.addAttribute("bookings",  bookings);
        model.addAttribute("active",    active);
        model.addAttribute("pending",   pending);
        model.addAttribute("cancelled", cancelled);
        model.addAttribute("completed", completed);

        return "my-bookings";
    }

    // ════════════════════════════════════════════════════════
    //  CANCEL BOOKING  →  POST /user/cancel-booking/{id}
    // ════════════════════════════════════════════════════════
    @PostMapping("/user/cancel-booking/{id}")
    public String cancelBooking(@PathVariable Long id,
                                 HttpSession session, RedirectAttributes ra) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        boolean cancelled = bookingService.cancelBooking(id, user);
        if (cancelled) {
            ra.addFlashAttribute("success", "Booking #" + id + " cancelled.");
        } else {
            ra.addFlashAttribute("error", "Booking #" + id + " could not be cancelled.");
        }
        return "redirect:/user/my-bookings";
    }
}