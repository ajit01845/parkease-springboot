package com.parkease.parkease.controller;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import com.parkease.parkease.service.PDFExportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Controller
@RequestMapping("/admin/reports")
@Slf4j
public class ReportController {

    @Autowired private PaymentRepository paymentRepository;
    @Autowired private ParkingBookingRepository parkingBookingRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PDFExportService pdfExportService;

    private boolean isAdminLoggedIn(HttpSession session) {
        return session.getAttribute("loggedInAdmin") != null;
    }

    // ─── DASHBOARD ─────────────────────────────────────────────────
    @GetMapping
    public String showReports(Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        try {
            // All-time stats for the dashboard cards
            List<Payment> allPayments = paymentRepository.findAll();
            List<ParkingBooking> allBookings = parkingBookingRepository.findAll();

            double totalRevenue = allPayments.stream()
                    .filter(p -> p.getPaymentStatus() == PaymentStatus.SUCCESS)
                    .mapToDouble(p -> p.getAmount().doubleValue())
                    .sum();

            long totalBookings     = allBookings.size();
            long completedBookings = allBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();
            long activeBookings    = allBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.ACTIVE).count();

            model.addAttribute("totalRevenue",      totalRevenue);
            model.addAttribute("totalBookings",     totalBookings);
            model.addAttribute("completedBookings", completedBookings);
            model.addAttribute("activeBookings",    activeBookings);
            model.addAttribute("totalUsers",        userRepository.count());
            model.addAttribute("totalPayments",     allPayments.size());
            model.addAttribute("admin",             session.getAttribute("loggedInAdmin"));

            return "admin/reports";
        } catch (Exception e) {
            log.error("Error loading reports page", e);
            return "redirect:/admin/dashboard?error=Failed+to+load+reports";
        }
    }

    // ─── EXPORT PAYMENTS ───────────────────────────────────────────
    // FIX: HTML form sends type="date" (yyyy-MM-dd) — use LocalDate, not LocalDateTime
    @PostMapping("/export/payments")
    public ResponseEntity<byte[]> exportPaymentsReport(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate,
            HttpSession session) {
        if (!isAdminLoggedIn(session)) return ResponseEntity.status(401).build();
        try {
            LocalDateTime from = fromDate.atStartOfDay();
            LocalDateTime to   = toDate.atTime(23, 59, 59);

            List<Payment> payments = paymentRepository.findAll().stream()
                    .filter(p -> p.getPaymentDate() != null
                            && !p.getPaymentDate().isBefore(from)
                            && !p.getPaymentDate().isAfter(to))
                    .toList();

            byte[] reportData = pdfExportService.generatePaymentReport(payments, from, to);
            String filename   = "ParkEase-Payment-Report-" + fromDate + "-to-" + toDate + ".pdf";

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(reportData);
        } catch (Exception e) {
            log.error("Error exporting payments report", e);
            return ResponseEntity.status(500).build();
        }
    }

    // ─── EXPORT BOOKINGS ───────────────────────────────────────────
    @PostMapping("/export/bookings")
    public ResponseEntity<byte[]> exportBookingsReport(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate,
            HttpSession session) {
        if (!isAdminLoggedIn(session)) return ResponseEntity.status(401).build();
        try {
            LocalDateTime from = fromDate.atStartOfDay();
            LocalDateTime to   = toDate.atTime(23, 59, 59);

            List<ParkingBooking> bookings = parkingBookingRepository.findAll().stream()
                    .filter(b -> b.getBookingDate() != null
                            && !b.getBookingDate().isBefore(from.toLocalDate())
                            && !b.getBookingDate().isAfter(to.toLocalDate()))
                    .toList();

            byte[] reportData = pdfExportService.generateBookingReport(bookings, from, to);
            String filename   = "ParkEase-Booking-Report-" + fromDate + "-to-" + toDate + ".pdf";

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(reportData);
        } catch (Exception e) {
            log.error("Error exporting bookings report", e);
            return ResponseEntity.status(500).build();
        }
    }

    // ─── EXPORT MONTHLY ────────────────────────────────────────────
    @PostMapping("/export/monthly-analytics")
    public ResponseEntity<byte[]> exportMonthlyAnalytics(
            @RequestParam String month,
            HttpSession session) {
        if (!isAdminLoggedIn(session)) return ResponseEntity.status(401).build();
        try {
            YearMonth yearMonth      = YearMonth.parse(month);
            LocalDateTime monthStart = yearMonth.atDay(1).atStartOfDay();
            LocalDateTime monthEnd   = yearMonth.atEndOfMonth().atTime(23, 59, 59);

            List<Payment> monthPayments = paymentRepository.findAll().stream()
                    .filter(p -> p.getPaymentDate() != null
                            && !p.getPaymentDate().isBefore(monthStart)
                            && !p.getPaymentDate().isAfter(monthEnd))
                    .toList();

            List<ParkingBooking> monthBookings = parkingBookingRepository.findAll().stream()
                    .filter(b -> b.getBookingDate() != null
                            && !b.getBookingDate().isBefore(monthStart.toLocalDate())
                            && !b.getBookingDate().isAfter(monthEnd.toLocalDate()))
                    .toList();

            List<User> allUsers = userRepository.findAll();

            byte[] reportData = pdfExportService.generateMonthlyAnalyticsReport(
                    monthPayments, monthBookings, allUsers, monthStart);
            String filename = "ParkEase-Monthly-Analytics-" + month + ".pdf";

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(reportData);
        } catch (Exception e) {
            log.error("Error exporting monthly analytics", e);
            return ResponseEntity.status(500).build();
        }
    }
}