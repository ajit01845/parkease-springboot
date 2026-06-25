package com.parkease.parkease.controller;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import com.parkease.parkease.service.BookingService;
import com.parkease.parkease.service.NotificationService;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Controller
@RequestMapping("/user")
public class PaymentController {

    @Autowired private ParkingBookingRepository bookingRepo;
    @Autowired private PaymentRepository        paymentRepo;
    @Autowired private ParkingSlotRepository    slotRepo;
    @Autowired private ParkingLocationRepository locationRepo;
    @Autowired private BookingService           bookingService;
    @Autowired private NotificationService      notificationService;
    @Autowired private PDFExportService         pdfExportService;

    // ── GET /user/payment/{bookingId} ────────────────────────────────
    @GetMapping("/payment/{id}")
    public String paymentPage(@PathVariable Long id,
                              HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        ParkingBooking booking = bookingRepo.findById(id).orElse(null);
        if (booking == null) return "redirect:/user/my-bookings";

        if (!booking.getUser().getId().equals(user.getId()))
            return "redirect:/user/my-bookings";

        // Accept PENDING_PAYMENT or BOOKED (legacy)
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT &&
            booking.getStatus() != BookingStatus.BOOKED)
            return "redirect:/user/my-bookings";

        double amount = booking.getAmount() != null ? booking.getAmount() : 0.0;
        if (amount <= 0 && (booking.getCouponCode() == null || booking.getCouponCode().isBlank())) {
            amount = BookingService.calculateAmount(booking.getDuration());
        }

        model.addAttribute("user",    user);
        model.addAttribute("booking", booking);
        model.addAttribute("amount",  (int) Math.ceil(amount));

        // Resolve location name for summary card
        String locationName = "—";
        try {
            ParkingSlot slot = slotRepo.findBySlotNumber(booking.getSlotNumber()).orElse(null);
            if (slot != null && slot.getLocationId() != null) {
                locationName = locationRepo.findById(slot.getLocationId())
                        .map(ParkingLocation::getLocationName).orElse("—");
            }
        } catch (Exception ignored) {}
        model.addAttribute("locationName", locationName);

        return "payment";
    }

    // ── POST /user/payment — process payment ─────────────────────────
    @PostMapping("/payment")
    public String processPayment(@RequestParam Long   bookingId,
                                 @RequestParam double amount,
                                 @RequestParam String paymentMethod,
                                 HttpSession session,
                                 RedirectAttributes ra) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        ParkingBooking booking = bookingRepo.findById(bookingId).orElse(null);
        if (booking == null) return "redirect:/user/my-bookings";

        if (!booking.getUser().getId().equals(user.getId()))
            return "redirect:/user/my-bookings";

        // Idempotency: already processed
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT &&
            booking.getStatus() != BookingStatus.BOOKED) {
            ra.addFlashAttribute("error", "This booking has already been processed.");
            return "redirect:/user/my-bookings";
        }

        // Build transaction ID
        String txnId = "TXN"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"))
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        // Save payment
        Payment payment = new Payment();
        payment.setParkingBooking(booking);
        payment.setAmount(amount);
        payment.setPaymentMethod(paymentMethod);
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setTransactionId(txnId);
        payment.setPaymentDate(LocalDateTime.now());
        paymentRepo.save(payment);

        // Confirm booking: PENDING_PAYMENT → ACTIVE (slot stays BOOKED)
        bookingService.confirmPayment(booking, payment);

        try { notificationService.notifyPaymentProcessed(user, payment, booking); }
        catch (Exception e) {
            System.err.println("[PaymentController] Notification failed: " + e.getMessage());
        }

        return "redirect:/user/payment-success/" + payment.getId();
    }

    // ── GET /user/payment-success/{paymentId} ───────────────────────
    @GetMapping("/payment-success/{paymentId}")
    public String paymentSuccess(@PathVariable Long paymentId,
                                 HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        Payment payment = paymentRepo.findById(paymentId).orElse(null);
        if (payment == null) return "redirect:/user/my-bookings";

        ParkingBooking booking = payment.getParkingBooking();
        if (!booking.getUser().getId().equals(user.getId()))
            return "redirect:/user/my-bookings";

        model.addAttribute("user",    user);
        model.addAttribute("payment", payment);
        model.addAttribute("booking", booking);
        model.addAttribute("amount",
                (int) Math.ceil(payment.getAmount() != null ? payment.getAmount() : 0.0));

        // Resolve location name from slot
        String locationName = "—";
        try {
            ParkingSlot slot = slotRepo.findBySlotNumber(booking.getSlotNumber()).orElse(null);
            if (slot != null && slot.getLocationId() != null) {
                locationName = locationRepo.findById(slot.getLocationId())
                        .map(ParkingLocation::getLocationName)
                        .orElse("—");
            }
        } catch (Exception ignored) {}
        model.addAttribute("locationName", locationName);

        return "payment-success";
    }

    // ── POST /user/cancel-payment/{bookingId} — cancel pending booking
    @PostMapping("/cancel-payment/{bookingId}")
    public String cancelPending(@PathVariable Long bookingId,
                                HttpSession session, RedirectAttributes ra) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        boolean done = bookingService.cancelPendingPayment(bookingId, user);
        if (done) ra.addFlashAttribute("success", "Booking cancelled and slot released.");
        else      ra.addFlashAttribute("error",   "Could not cancel this booking.");
        return "redirect:/user/my-bookings";
    }

    // ── GET /user/download-parking-pass/{paymentId} — download parking pass PDF
    @GetMapping("/download-parking-pass/{paymentId}")
    public ResponseEntity<byte[]> downloadParkingPass(@PathVariable Long paymentId,
                                                       HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return ResponseEntity.status(401).build();

        Payment payment = paymentRepo.findById(paymentId).orElse(null);
        if (payment == null) return ResponseEntity.notFound().build();

        ParkingBooking booking = payment.getParkingBooking();
        if (!booking.getUser().getId().equals(user.getId())) {
            return ResponseEntity.status(403).build();
        }

        String vehicleNumber = booking.getVehicleNumber() != null ? booking.getVehicleNumber() : user.getVehicleNumber();
        byte[] pdfBytes = pdfExportService.generateParkingPass(booking, payment, vehicleNumber);

        if (pdfBytes.length == 0) {
            return ResponseEntity.internalServerError().build();
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "parking-pass-BK" + booking.getId() + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }
}