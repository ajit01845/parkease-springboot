package com.parkease.parkease.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import com.parkease.parkease.service.BookingService;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired private UserRepository            userRepository;
    @Autowired private ParkingBookingRepository  bookingRepository;
    @Autowired private ParkingSlotRepository     slotRepository;
    @Autowired private AdminRepository           adminRepository;
    @Autowired private PaymentRepository         paymentRepository;
    @Autowired private BookingService            bookingService;
    @Autowired private ParkingLocationRepository locationRepository;

    // ── session helper ─────────────────────────────────────────────────────
    private Admin getAdmin(HttpSession session) {
        return (Admin) session.getAttribute("loggedInAdmin");
    }

    private String checkAdmin(HttpSession session, Model model) {
        Admin admin = getAdmin(session);
        if (admin == null) return "redirect:/admin/login";
        model.addAttribute("admin", admin);
        return null;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  DASHBOARD  →  /admin/dashboard
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        long totalUsers    = userRepository.count();
        long totalBookings = bookingRepository.count();
        long activeParking = bookingRepository.countByStatus(BookingStatus.ACTIVE);
        long totalSlots    = slotRepository.count();
        long freeSlots     = slotRepository.countByStatus(ParkingSlot.AVAILABLE);

        Double totalRevenue = paymentRepository.getTotalRevenue();
        if (totalRevenue == null) totalRevenue = 0.0;

        model.addAttribute("totalUsers",     totalUsers);
        model.addAttribute("totalBookings",  totalBookings);
        model.addAttribute("activeParking",  activeParking);
        model.addAttribute("availableSlots", freeSlots);
        model.addAttribute("totalSlots",     totalSlots);
        model.addAttribute("totalRevenue",   totalRevenue.longValue());
        model.addAttribute("recentBookings", bookingRepository.findTop5ByOrderByCreatedAtDesc());

        return "admin/admin-dashboard";
    }

    // ══════════════════════════════════════════════════════════════════════
    //  MANAGE USERS  →  /admin/users
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/manage-users")
    public String manageUsersAlias() { return "redirect:/admin/users"; }

    @GetMapping("/users")
    public String manageUsers(HttpSession session, Model model,
                              @RequestParam(required = false) String success,
                              @RequestParam(required = false) String error) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        List<User> users = userRepository.findAll();
        model.addAttribute("users",        users);
        model.addAttribute("totalUsers",   users.size());
        model.addAttribute("activeUsers",  users.stream().filter(u -> !u.isBlocked()).count());
        model.addAttribute("blockedUsers", users.stream().filter(User::isBlocked).count());
        if (success != null) model.addAttribute("success", success);
        if (error   != null) model.addAttribute("error",   error);
        return "admin/manage-users";
    }

    @PostMapping("/users/delete/{id}")
    public String deleteUser(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";
        try {
            userRepository.deleteById(id);
            return "redirect:/admin/users?success=User+deleted+successfully.";
        } catch (Exception e) {
            return "redirect:/admin/users?error=Cannot+delete+user+with+active+bookings.";
        }
    }

    @PostMapping("/users/block/{id}")
    public String blockUser(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";
        userRepository.findById(id).ifPresent(u -> {
            u.setBlocked(!u.isBlocked());
            userRepository.save(u);
        });
        return "redirect:/admin/users?success=User+status+updated.";
    }

    @GetMapping("/users/view/{id}")
    public String viewUser(@PathVariable Long id, HttpSession session, Model model) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        User user = userRepository.findById(id).orElse(null);
        if (user == null) return "redirect:/admin/users?error=User+not+found.";

        List<ParkingBooking> bookings = bookingRepository.findByUserOrderByCreatedAtDesc(user);
        List<com.parkease.parkease.model.Payment> payments = new java.util.ArrayList<>();
        for (ParkingBooking booking : bookings) {
            payments.addAll(paymentRepository.findByParkingBookingId(booking.getId()));
        }
        payments.sort((p1, p2) -> p2.getPaymentDate().compareTo(p1.getPaymentDate()));

        double totalAmount = payments.stream()
            .filter(p -> p.getPaymentStatus() == com.parkease.parkease.model.PaymentStatus.SUCCESS)
            .mapToDouble(com.parkease.parkease.model.Payment::getAmount).sum();
        long completedBookings = bookings.stream()
            .filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();

        model.addAttribute("viewUser",          user);
        model.addAttribute("user",              user);
        model.addAttribute("userBookings",      bookings);
        model.addAttribute("userPayments",      payments);
        model.addAttribute("totalBookings",     bookings.size());
        model.addAttribute("totalPayments",     payments.size());
        model.addAttribute("totalSpent",        totalAmount);
        model.addAttribute("completedBookings", completedBookings);
        return "admin/View user";
    }

    // ══════════════════════════════════════════════════════════════════════
    //  MANAGE SLOTS + LOCATIONS  →  /admin/slots
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/slots")
    public String manageSlots(HttpSession session, Model model,
                              @RequestParam(required = false) String success,
                              @RequestParam(required = false) String error) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        List<ParkingSlot> slots = slotRepository.findAll();
        model.addAttribute("slots",       slots);
        model.addAttribute("totalSlots",  slots.size());
        model.addAttribute("freeSlots",   slots.stream().filter(s -> ParkingSlot.AVAILABLE.equals(s.getStatus())).count());
        model.addAttribute("bookedSlots", slots.stream().filter(s -> ParkingSlot.BOOKED.equals(s.getStatus())).count());
        model.addAttribute("occSlots",    slots.stream().filter(s -> ParkingSlot.OCCUPIED.equals(s.getStatus())).count());
        model.addAttribute("maintSlots",  slots.stream().filter(s -> ParkingSlot.MAINTENANCE.equals(s.getStatus())).count());
        if (success != null) model.addAttribute("success", success);
        if (error   != null) model.addAttribute("error",   error);

        // ── PATCH: expose ALL locations (multi-location support) ────────────
        List<ParkingLocation> allLocations = locationRepository.findAllByOrderByLocationNameAsc();
        // Enrich with live slot counts
        for (ParkingLocation loc : allLocations) {
            long total     = slotRepository.countByLocationId(loc.getId());
            long available = slotRepository.countByLocationIdAndStatus(loc.getId(), ParkingSlot.AVAILABLE);
            loc.setTotalSlots((int) total);
            loc.setAvailableSlots((int) available);
        }
        model.addAttribute("allLocations",   allLocations);
        model.addAttribute("totalLocations", allLocations.size());

        // Backwards-compat: single currentLocation for legacy template section
        model.addAttribute("currentLocation",
                allLocations.isEmpty() ? null : allLocations.get(0));

        return "admin/manage-slots";
    }

    // ── PATCH: ADD new location (replaces old single-location /location/save) ─
    // Old endpoint /admin/location/save is kept as a redirect alias below.
    @GetMapping("/location/add")
    public String showAddLocationForm(HttpSession session, Model model) {
        String r = checkAdmin(session, model);
        if (r != null) return r;
        
        // Load all existing locations for reference
        List<ParkingLocation> allLocations = locationRepository.findAllByOrderByLocationNameAsc();
        for (ParkingLocation loc : allLocations) {
            long total     = slotRepository.countByLocationId(loc.getId());
            long available = slotRepository.countByLocationIdAndStatus(loc.getId(), ParkingSlot.AVAILABLE);
            loc.setTotalSlots((int) total);
            loc.setAvailableSlots((int) available);
        }
        model.addAttribute("allLocations",   allLocations);
        model.addAttribute("totalLocations", allLocations.size());
        return "admin/manage-slots";
    }

    @PostMapping("/location/add")
    public String addLocation(@RequestParam String locationName,
                              @RequestParam String address,
                              @RequestParam Double latitude,
                              @RequestParam Double longitude,
                              HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        if (locationName == null || locationName.isBlank())
            return "redirect:/admin/slots?error=Location+name+is+required.";

        // Duplicate check
        if (locationRepository.findByLocationNameIgnoreCase(locationName.trim()).isPresent())
            return "redirect:/admin/slots?error=Location+" + encode(locationName) + "+already+exists.";

        ParkingLocation loc = new ParkingLocation(
                locationName.trim(), address.trim(), latitude, longitude);
        loc.setTotalSlots(0); // no slots assigned yet
        try {
            locationRepository.save(loc);
            return "redirect:/admin/slots?success=Location+" + encode(locationName) + "+added.+Marker+now+visible+on+map.";
        } catch (Exception e) {
            return "redirect:/admin/slots?error=Failed+to+save+location.+Database+error.";
        }
    }

    // ── PATCH: UPDATE existing location ──────────────────────────────────────
    @PostMapping("/location/update/{id}")
    public String updateLocation(@PathVariable Long id,
                                 @RequestParam String locationName,
                                 @RequestParam String address,
                                 @RequestParam Double latitude,
                                 @RequestParam Double longitude,
                                 HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        ParkingLocation loc = locationRepository.findById(id).orElse(null);
        if (loc == null) return "redirect:/admin/slots?error=Location+not+found.";

        loc.setLocationName(locationName.trim());
        loc.setAddress(address.trim());
        loc.setLatitude(latitude);
        loc.setLongitude(longitude);
        loc.setTotalSlots((int) slotRepository.countByLocationId(id));
        locationRepository.save(loc);

        return "redirect:/admin/slots?success=Location+updated.+Map+marker+moved.";
    }

    // ── PATCH: DELETE location ───────────────────────────────────────────────
    @PostMapping("/location/delete/{id}")
    public String deleteLocation(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        long slotCount = slotRepository.countByLocationId(id);
        if (slotCount > 0)
            return "redirect:/admin/slots?error=Cannot+delete+location+with+" + slotCount + "+assigned+slots.";

        locationRepository.deleteById(id);
        return "redirect:/admin/slots?success=Location+deleted.+Marker+removed+from+map.";
    }

    // ── Legacy alias: old /admin/location/save now redirects to add ───────────
    // (Keeps manage-slots.html form working without template change during transition)
    @PostMapping("/location/save")
    public String saveLocationLegacy(@RequestParam String locationName,
                                     @RequestParam String address,
                                     @RequestParam Double latitude,
                                     @RequestParam Double longitude,
                                     HttpSession session) {
        // Reuse add logic: if a location with this exact name exists, update it
        if (getAdmin(session) == null) return "redirect:/admin/login";

        ParkingLocation existing = locationRepository
                .findByLocationNameIgnoreCase(locationName.trim()).orElse(null);

        if (existing != null) {
            existing.setAddress(address.trim());
            existing.setLatitude(latitude);
            existing.setLongitude(longitude);
            existing.setTotalSlots((int) slotRepository.countByLocationId(existing.getId()));
            locationRepository.save(existing);
        } else {
            ParkingLocation loc = new ParkingLocation(
                    locationName.trim(), address.trim(), latitude, longitude);
            loc.setTotalSlots(0);
            locationRepository.save(loc);
        }
        return "redirect:/admin/slots?success=Location+saved.+Marker+visible+on+map.";
    }

    // ── PATCH: ADD slot — now accepts optional locationId / block / floor ─────
    @PostMapping("/slots/add")
    public String addSlot(@RequestParam String slotNumber,
                          @RequestParam(defaultValue = "A") String zone,
                          @RequestParam(defaultValue = "Regular") String type,
                          @RequestParam(defaultValue = "AVAILABLE") String status,
                          @RequestParam(defaultValue = "false") boolean evCharging,
                          @RequestParam(required = false) Long locationId,
                          @RequestParam(required = false) String block,
                          @RequestParam(required = false) String floor,
                          HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        if (slotNumber == null || slotNumber.isBlank())
            return "redirect:/admin/slots?error=Slot+number+is+required.";

        if (slotRepository.findBySlotNumber(slotNumber.toUpperCase().trim()).isPresent())
            return "redirect:/admin/slots?error=Slot+" + slotNumber + "+already+exists.";

        String safeStatus = ParkingSlot.MAINTENANCE.equals(status)
                ? ParkingSlot.MAINTENANCE : ParkingSlot.AVAILABLE;

        ParkingSlot slot = new ParkingSlot();
        slot.setSlotNumber(slotNumber.toUpperCase().trim());
        slot.setZone(zone);
        slot.setType(type);
        slot.setStatus(safeStatus);
        slot.setEvCharging(evCharging);
        // NEW: location hierarchy
        if (locationId != null) slot.setLocationId(locationId);
        if (block != null && !block.isBlank()) slot.setBlock(block.trim());
        if (floor != null && !floor.isBlank()) slot.setFloor(floor.trim());
        slotRepository.save(slot);

        // Update totalSlots counter on the location
        if (locationId != null) {
            locationRepository.findById(locationId).ifPresent(loc -> {
                loc.setTotalSlots((int) slotRepository.countByLocationId(locationId));
                locationRepository.save(loc);
            });
        }

        return "redirect:/admin/slots?success=Slot+" + slotNumber + "+added+successfully!";
    }

    @PostMapping("/slots/update/{id}")
    public String updateSlot(@PathVariable Long id,
                             @RequestParam String status,
                             HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        if (!ParkingSlot.AVAILABLE.equals(status) && !ParkingSlot.OCCUPIED.equals(status)
                && !ParkingSlot.MAINTENANCE.equals(status))
            return "redirect:/admin/slots?error=Invalid+status+value.";

        slotRepository.findById(id).ifPresent(s -> {
            s.setStatus(status);
            slotRepository.save(s);
        });
        return "redirect:/admin/slots?success=Slot+status+updated!";
    }

    @PostMapping("/slots/delete/{id}")
    public String deleteSlot(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";

        ParkingSlot slot = slotRepository.findById(id).orElse(null);
        if (slot == null) return "redirect:/admin/slots?error=Slot+not+found.";
        if (ParkingSlot.BOOKED.equals(slot.getStatus()))
            return "redirect:/admin/slots?error=Cannot+delete+Slot+" + slot.getSlotNumber()
                    + "+while+it+has+an+active+booking.";

        Long locId = slot.getLocationId();
        slotRepository.deleteById(id);

        // Update totalSlots counter
        if (locId != null) {
            locationRepository.findById(locId).ifPresent(loc -> {
                loc.setTotalSlots((int) slotRepository.countByLocationId(locId));
                locationRepository.save(loc);
            });
        }
        return "redirect:/admin/slots?success=Slot+deleted.";
    }

    // ══════════════════════════════════════════════════════════════════════
    //  BOOKINGS  →  /admin/bookings
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/bookings")
    public String viewBookings(HttpSession session, Model model,
                               @RequestParam(required = false) String success) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        List<ParkingBooking> bookings = bookingRepository.findAllByOrderByCreatedAtDesc();
        model.addAttribute("bookings",       bookings);
        model.addAttribute("totalBookings",  bookings.size());
        model.addAttribute("bookedCount",    bookingRepository.countByStatus(BookingStatus.BOOKED));
        model.addAttribute("activeCount",    bookingRepository.countByStatus(BookingStatus.ACTIVE));
        model.addAttribute("completedCount", bookingRepository.countByStatus(BookingStatus.COMPLETED));
        model.addAttribute("cancelledCount", bookingRepository.countByStatus(BookingStatus.CANCELLED));
        if (success != null) model.addAttribute("success", success);
        return "admin/view-bookings";
    }

    @PostMapping("/bookings/complete/{id}")
    public String completeBooking(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";
        bookingRepository.findById(id).ifPresent(b -> {
            b.setStatus(BookingStatus.COMPLETED);
            bookingRepository.save(b);
            bookingService.releaseSlot(b.getSlotNumber());
        });
        return "redirect:/admin/bookings?success=Booking+marked+as+completed.";
    }

    @PostMapping("/bookings/cancel/{id}")
    public String cancelBooking(@PathVariable Long id, HttpSession session) {
        if (getAdmin(session) == null) return "redirect:/admin/login";
        bookingRepository.findById(id).ifPresent(b -> {
            b.setStatus(BookingStatus.CANCELLED);
            bookingRepository.save(b);
            bookingService.releaseSlot(b.getSlotNumber());
        });
        return "redirect:/admin/bookings?success=Booking+cancelled.";
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PAYMENTS  →  /admin/payments
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/payments")
    public String viewPayments(HttpSession session, Model model) {
        String r = checkAdmin(session, model);
        if (r != null) return r;

        List<Payment> payments = paymentRepository.findAllByOrderByPaymentDateDesc();
        Double totalRevenue = paymentRepository.getTotalRevenue();
        if (totalRevenue == null) totalRevenue = 0.0;

        long paidCount    = payments.stream().filter(p -> p.getPaymentStatus() == PaymentStatus.SUCCESS).count();
        long pendingCount = payments.stream().filter(p -> p.getPaymentStatus() == PaymentStatus.PENDING).count();
        long failedCount  = payments.stream().filter(p -> p.getPaymentStatus() == PaymentStatus.FAILED).count();

        model.addAttribute("payments",     payments);
        model.addAttribute("totalRevenue", totalRevenue.longValue());
        model.addAttribute("paidCount",    paidCount);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("failedCount",  failedCount);
        return "admin/admin-payments";
    }

    // ══════════════════════════════════════════════════════════════════════
    //  ADMIN PROFILE  →  /admin/profile
    // ══════════════════════════════════════════════════════════════════════
    @GetMapping("/profile")
    public String adminProfile(HttpSession session, Model model,
                               @RequestParam(required = false) String success,
                               @RequestParam(required = false) String error) {
        String r = checkAdmin(session, model);
        if (r != null) return r;
        if (success != null) model.addAttribute("success", success);
        if (error   != null) model.addAttribute("error",   error);
        return "admin/admin-profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam String name,
                                @RequestParam String email,
                                @RequestParam(required = false) String phone,
                                @RequestParam(required = false) String username,
                                HttpSession session) {
        Admin admin = getAdmin(session);
        if (admin == null) return "redirect:/admin/login";
        admin.setName(name.trim());
        admin.setEmail(email.trim());
        if (phone    != null && !phone.isBlank())    admin.setPhone(phone.trim());
        if (username != null && !username.isBlank()) admin.setUsername(username.trim());
        adminRepository.save(admin);
        session.setAttribute("loggedInAdmin", admin);
        return "redirect:/admin/profile?success=Profile+updated+successfully!";
    }

    @PostMapping("/profile/change-password")
    public String changePassword(@RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 HttpSession session) {
        Admin admin = getAdmin(session);
        if (admin == null) return "redirect:/admin/login";
        if (!admin.getPassword().equals(currentPassword))
            return "redirect:/admin/profile?error=Current+password+is+incorrect.";
        if (!newPassword.equals(confirmPassword))
            return "redirect:/admin/profile?error=New+passwords+do+not+match.";
        if (newPassword.length() < 8)
            return "redirect:/admin/profile?error=Password+must+be+at+least+8+characters.";
        admin.setPassword(newPassword);
        adminRepository.save(admin);
        session.setAttribute("loggedInAdmin", admin);
        return "redirect:/admin/profile?success=Password+changed+successfully!";
    }

    // ── Utility ────────────────────────────────────────────────────────────
    private String encode(String v) {
        try {
            return java.net.URLEncoder.encode(v, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return v;
        }
    }
}