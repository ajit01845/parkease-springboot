package com.parkease.parkease.controller;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import com.parkease.parkease.service.BookingService;
import com.parkease.parkease.service.PDFExportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/user")
public class ParkingExitController {

    @Autowired
    private ParkingBookingRepository bookingRepository;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private PDFExportService pdfExportService;

    // ── GET /user/parking-exit ──────────────────────────────────
    @GetMapping("/parking-exit")
    public String exitPage(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // ✅ FIX: Use BookingService.getActiveBooking() to match book-parking page detection
        // This ensures parking-exit shows the SAME booking that book-parking warned about
        Optional<ParkingBooking> activeBooking = bookingService.getActiveBooking(user);
        
        // Convert to list for template iteration (no date filter to match book-parking behavior)
        List<ParkingBooking> activeBookings = activeBooking
            .map(List::of)
            .orElse(List.of());

        // ✅ FIX: "Booking History (Today)" was previously rendering the SAME
        // ${activeToday} list (which by definition only ever contains
        // BOOKED/ACTIVE bookings) — so a just-completed exit could never show
        // up there. Wire up the already-existing-but-unused repository query
        // for today's COMPLETED bookings instead.
        List<ParkingBooking> completedToday = bookingService.getCompletedToday(user);

        // ── All attributes the template needs ──────────────────
        model.addAttribute("user", user);
        model.addAttribute("activeToday", activeBookings);  // th:each="booking : ${activeToday}"
                                                             // th:if="${activeToday.empty}"
                                                             // th:text="${activeToday.size()}"
        model.addAttribute("completedToday", completedToday);
        return "parking-exit";
    }

    // ── GET /user/parking-exit/{id} ─────────────────────────────
    // ✅ FIX: there was no GET mapping for this path at all. Navigating to it
    // directly (browser back button after the POST redirect, a bookmarked
    // link, a refresh, etc.) fell through to Spring's bare Whitelabel error
    // page — the page that's missing a proper <!DOCTYPE html>, which is what
    // triggered the "Quirks Mode" warning reported against this URL. This
    // harmlessly redirects back to the real exit page instead of erroring.
    @GetMapping("/parking-exit/{id}")
    public String exitPageWithId(@PathVariable Long id, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        return "redirect:/user/parking-exit";
    }

    // ── POST /user/parking-exit/{id} ────────────────────────────
    @PostMapping("/parking-exit/{id}")
    public String recordExit(@PathVariable Long id,
                             HttpSession session,
                             Model model) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // ✅ FIX: Use BookingService.completeExit() instead of direct mutation
        // This ensures:
        // 1. Booking status is updated to COMPLETED
        // 2. Slot status is released back to AVAILABLE (via releaseSlot())
        // 3. Business rules are enforced in one place (service layer)
        // 4. Any internal failure is caught inside completeExit() itself and
        //    returns false here instead of throwing a 500 back to the browser
        if (bookingService.completeExit(id, user)) {
            // Fetch the updated booking to display on success page
            Optional<ParkingBooking> booking = bookingRepository.findById(id);
            if (booking.isPresent()) {
                model.addAttribute("booking", booking.get());
                return "parking-exit-success";
            }
        }

        // On failure, redirect back to exit page with error
        return "redirect:/user/parking-exit";
    }

    // ── GET /user/parking-exit/{id}/receipt ───────────────────────
    @GetMapping("/parking-exit/{id}/receipt")
    public ResponseEntity<byte[]> downloadExitReceipt(@PathVariable Long id,
                                                       HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return ResponseEntity.status(403).build();

        Optional<ParkingBooking> booking = bookingRepository.findByIdAndUser(id, user);
        if (booking.isEmpty()) return ResponseEntity.notFound().build();

        byte[] pdfBytes = pdfExportService.generateExitReceipt(booking.get());
        if (pdfBytes.length == 0) return ResponseEntity.internalServerError().build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "parking-exit-receipt-" + id + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }
}