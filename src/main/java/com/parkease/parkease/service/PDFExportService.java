package com.parkease.parkease.service;

import com.parkease.parkease.model.*;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Slf4j
public class PDFExportService {

    private final DateTimeFormatter dateFormatter     = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss");

    // ── Safe display name helper ───────────────────────────────────────
    // FIX: username is optional (nullable). Using it directly with substring()
    // caused NullPointerException whenever a user registered without a username.
    // Always fall back to name (which is @Column(nullable=false)).
    private String safeDisplayName(User user, int maxLen) {
        String raw = (user.getUsername() != null && !user.getUsername().isBlank())
                     ? user.getUsername()
                     : user.getName();
        if (raw == null) raw = "Unknown";
        return raw.substring(0, Math.min(maxLen, raw.length()));
    }

    // ── Helper method to add text to PDF ───────────────────────────────
    private void addText(PDPageContentStream contentStream, String text, float x, float y, PDFont font, float fontSize) throws IOException {
        contentStream.setFont(font, fontSize);
        contentStream.beginText();
        contentStream.newLineAtOffset(x, y);
        contentStream.showText(text);
        contentStream.endText();
    }

    // ════════════════════════════════════════════════════════════════
    //  PAYMENT REPORT
    // ════════════════════════════════════════════════════════════════
    public byte[] generatePaymentReport(List<Payment> payments,
                                        LocalDateTime fromDate, LocalDateTime toDate) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            PDPage page = new PDPage();
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float yPosition = 750;
                float margin = 50;
                
                // Title
                addText(contentStream, "PARKEASE - PAYMENT REPORT", margin, yPosition, PDType1Font.HELVETICA_BOLD, 16);
                yPosition -= 30;
                
                // Report Date and Period
                addText(contentStream, "Report Date: " + LocalDateTime.now().format(dateTimeFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Period: " + fromDate.format(dateFormatter) + " to " + toDate.format(dateFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Summary
                long successfulPayments = payments.stream()
                        .filter(p -> p.getPaymentStatus() == PaymentStatus.SUCCESS)
                        .count();
                double totalAmount = payments.stream()
                        .mapToDouble(p -> p.getAmount() != null ? p.getAmount() : 0.0)
                        .sum();
                
                addText(contentStream, "SUMMARY", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Total Payments: " + payments.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Successful Payments: " + successfulPayments, margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Total Amount: ₹" + String.format("%.2f", totalAmount), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Payment Details Header
                addText(contentStream, "PAYMENT DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Payment ID       | User                | Amount          | Status               | Date", margin, yPosition, PDType1Font.HELVETICA_BOLD, 9);
                yPosition -= 15;
                addText(contentStream, "--------------------------------------------------------------------------------", margin, yPosition, PDType1Font.HELVETICA, 9);
                yPosition -= 15;
                
                // Payment Details
                PDPageContentStream currentStream = contentStream;
                for (Payment p : payments) {
                    if (yPosition < 50) {
                        currentStream.close();
                        page = new PDPage();
                        document.addPage(page);
                        currentStream = new PDPageContentStream(document, page);
                        yPosition = 750;
                    }
                    
                    String userDisplay = safeDisplayName(p.getBooking().getUser(), 20);
                    String amountDisplay = p.getAmount() != null ? "₹" + String.format("%.2f", p.getAmount()) : "₹0.00";
                    String dateDisplay = p.getPaymentDate() != null ? p.getPaymentDate().format(dateFormatter) : "N/A";
                    
                    String line = String.format("%-17s | %-20s | %-15s | %-20s | %s",
                            p.getId(), userDisplay, amountDisplay, p.getStatus(), dateDisplay);
                    addText(currentStream, line, margin, yPosition, PDType1Font.HELVETICA, 9);
                    yPosition -= 15;
                }
                if (currentStream != contentStream) {
                    currentStream.close();
                }
                
                // Footer
                yPosition -= 20;
                addText(contentStream, "Generated by ParkEase System", margin, yPosition, PDType1Font.HELVETICA, 10);
            }
            
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (Exception e) {
            log.error("Error generating payment report", e);
            return new byte[0];
        }
    }

    // ════════════════════════════════════════════════════════════════
    //  BOOKING REPORT
    // ════════════════════════════════════════════════════════════════
    public byte[] generateBookingReport(List<ParkingBooking> bookings,
                                        LocalDateTime fromDate, LocalDateTime toDate) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            PDPage page = new PDPage();
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float yPosition = 750;
                float margin = 50;
                
                // Title
                addText(contentStream, "PARKEASE - BOOKING REPORT", margin, yPosition, PDType1Font.HELVETICA_BOLD, 16);
                yPosition -= 30;
                
                // Report Date and Period
                addText(contentStream, "Report Date: " + LocalDateTime.now().format(dateTimeFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Period: " + fromDate.format(dateFormatter) + " to " + toDate.format(dateFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Summary
                long activeBookings = bookings.stream().filter(b -> b.getStatus() == BookingStatus.ACTIVE).count();
                long completedBookings = bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();
                
                addText(contentStream, "SUMMARY", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Total Bookings: " + bookings.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Active Bookings: " + activeBookings, margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Completed Bookings: " + completedBookings, margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Booking Details Header
                addText(contentStream, "BOOKING DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Booking ID    | User                | Slot       | Status               | Date", margin, yPosition, PDType1Font.HELVETICA_BOLD, 9);
                yPosition -= 15;
                addText(contentStream, "--------------------------------------------------------------------------------", margin, yPosition, PDType1Font.HELVETICA, 9);
                yPosition -= 15;
                
                // Booking Details
                PDPageContentStream currentStream = contentStream;
                for (ParkingBooking b : bookings) {
                    if (yPosition < 50) {
                        currentStream.close();
                        page = new PDPage();
                        document.addPage(page);
                        currentStream = new PDPageContentStream(document, page);
                        yPosition = 750;
                    }
                    
                    String userDisplay = safeDisplayName(b.getUser(), 20);
                    String dateDisplay = b.getBookingDate() != null ? b.getBookingDate().format(dateFormatter) : "N/A";
                    
                    String line = String.format("%-14s | %-20s | %-10s | %-20s | %s",
                            b.getId(), userDisplay, b.getSlotNumber(), b.getStatus().toString(), dateDisplay);
                    addText(currentStream, line, margin, yPosition, PDType1Font.HELVETICA, 9);
                    yPosition -= 15;
                }
                if (currentStream != contentStream) {
                    currentStream.close();
                }
                
                // Footer
                yPosition -= 20;
                addText(contentStream, "Generated by ParkEase System", margin, yPosition, PDType1Font.HELVETICA, 10);
            }
            
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (Exception e) {
            log.error("Error generating booking report", e);
            return new byte[0];
        }
    }

    // ════════════════════════════════════════════════════════════════
    //  MONTHLY ANALYTICS REPORT
    // ════════════════════════════════════════════════════════════════
    public byte[] generateMonthlyAnalyticsReport(List<Payment> payments,
                                                  List<ParkingBooking> bookings,
                                                  List<User> users,
                                                  LocalDateTime month) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            PDPage page = new PDPage();
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float yPosition = 750;
                float margin = 50;
                
                // Title
                addText(contentStream, "PARKEASE - MONTHLY ANALYTICS REPORT", margin, yPosition, PDType1Font.HELVETICA_BOLD, 16);
                yPosition -= 30;
                
                // Month and Generated Date
                addText(contentStream, "Month: " + month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Generated: " + LocalDateTime.now().format(dateTimeFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Financial Metrics
                double revenue = payments.stream()
                        .filter(p -> p.getPaymentStatus() == PaymentStatus.SUCCESS)
                        .mapToDouble(p -> p.getAmount() != null ? p.getAmount() : 0.0)
                        .sum();
                
                addText(contentStream, "FINANCIAL METRICS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Total Revenue: ₹" + String.format("%.2f", revenue), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Total Payments Processed: " + payments.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Average Payment: ₹" + String.format("%.2f",
                        payments.isEmpty() ? 0 : revenue / payments.size()), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Booking Metrics
                addText(contentStream, "BOOKING METRICS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Total Bookings: " + bookings.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Completed: " + bookings.stream()
                        .filter(b -> b.getStatus() == BookingStatus.COMPLETED).count(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Active: " + bookings.stream()
                        .filter(b -> b.getStatus() == BookingStatus.ACTIVE).count(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Cancelled: " + bookings.stream()
                        .filter(b -> b.getStatus() == BookingStatus.CANCELLED).count(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // User Metrics
                addText(contentStream, "USER METRICS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                addText(contentStream, "Total Users: " + users.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Bookings This Month: " + bookings.size(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Booking Rate: " + String.format("%.2f%%",
                        users.isEmpty() ? 0 : (bookings.size() * 100.0 / users.size())), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Footer
                addText(contentStream, "Generated by ParkEase System", margin, yPosition, PDType1Font.HELVETICA, 10);
            }
            
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (Exception e) {
            log.error("Error generating monthly analytics report", e);
            return new byte[0];
        }
    }

    public String formatDate(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(dateFormatter);
    }

    public String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(dateTimeFormatter);
    }

    // ════════════════════════════════════════════════════════════════
    //  EXIT RECEIPT
    // ════════════════════════════════════════════════════════════════
    public byte[] generateExitReceipt(ParkingBooking booking) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            PDPage page = new PDPage();
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float yPosition = 750;
                float margin = 50;
                
                // Title
                addText(contentStream, "PARKEASE - PARKING EXIT RECEIPT", margin, yPosition, PDType1Font.HELVETICA_BOLD, 16);
                yPosition -= 30;
                
                // Receipt Date
                addText(contentStream, "Receipt Date: " + LocalDateTime.now().format(dateTimeFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Booking Details Header
                addText(contentStream, "BOOKING DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                
                addText(contentStream, "Booking ID: " + booking.getId(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Vehicle Number: " + (booking.getVehicleNumber() != null ? booking.getVehicleNumber() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Slot Number: " + booking.getSlotNumber(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Booking Date: " + (booking.getBookingDate() != null ? booking.getBookingDate().format(dateFormatter) : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Start Time: " + (booking.getStartTime() != null ? booking.getStartTime().toString() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "End Time: " + (booking.getEndTime() != null ? booking.getEndTime().toString() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Exit Details Header
                addText(contentStream, "EXIT DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                
                addText(contentStream, "Actual Exit Time: " + (booking.getExitTime() != null ? booking.getExitTime().format(dateTimeFormatter) : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Actual Duration: " + (booking.getActualDurationMinutes() != null ? booking.getActualDurationMinutes() + " minutes" : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Payment Details Header
                addText(contentStream, "PAYMENT DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                
                addText(contentStream, "Base Amount (Booked Time): ₹" + String.format("%.2f", booking.getBaseAmount() != null ? booking.getBaseAmount() : 0.0), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                
                if (booking.getOverstayDurationMinutes() != null && booking.getOverstayDurationMinutes() > 0) {
                    addText(contentStream, "Overstay Duration: " + booking.getOverstayDurationMinutes() + " minutes", margin, yPosition, PDType1Font.HELVETICA, 10);
                    yPosition -= 15;
                    addText(contentStream, "Overstay Charges: ₹" + String.format("%.2f", booking.getOverstayAmount() != null ? booking.getOverstayAmount() : 0.0), margin, yPosition, PDType1Font.HELVETICA, 10);
                    yPosition -= 15;
                }
                
                addText(contentStream, "--------------------------------------------------------------------------------", margin, yPosition, PDType1Font.HELVETICA, 9);
                yPosition -= 15;
                addText(contentStream, "TOTAL AMOUNT: ₹" + String.format("%.2f", booking.getFinalAmount() != null ? booking.getFinalAmount() : 0.0), margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 30;
                
                // Footer
                addText(contentStream, "Thank you for using ParkEase!", margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Generated by ParkEase System", margin, yPosition, PDType1Font.HELVETICA, 10);
            }
            
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (Exception e) {
            log.error("Error generating exit receipt", e);
            return new byte[0];
        }
    }

    // ════════════════════════════════════════════════════════════════
    //  PARKING PASS
    // ════════════════════════════════════════════════════════════════
    public byte[] generateParkingPass(ParkingBooking booking, Payment payment, String vehicleNumber) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            PDPage page = new PDPage();
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float yPosition = 750;
                float margin = 50;
                
                // Title
                addText(contentStream, "PARKEASE - PARKING PASS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 16);
                yPosition -= 30;
                
                // Pass Date
                addText(contentStream, "Generated: " + LocalDateTime.now().format(dateTimeFormatter), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Booking Details Header
                addText(contentStream, "BOOKING DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                
                addText(contentStream, "Booking ID: BK" + booking.getId(), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Vehicle Number: " + (vehicleNumber != null ? vehicleNumber : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Slot Number: " + booking.getSlotNumber(), margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 15;
                addText(contentStream, "Booking Date: " + (booking.getBookingDate() != null ? booking.getBookingDate().format(dateFormatter) : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Entry Time: " + (booking.getStartTime() != null ? booking.getStartTime().toString() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Exit Time: " + (booking.getEndTime() != null ? booking.getEndTime().toString() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Duration: " + booking.getDuration() + " minutes", margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Payment Details Header
                addText(contentStream, "PAYMENT DETAILS", margin, yPosition, PDType1Font.HELVETICA_BOLD, 12);
                yPosition -= 20;
                
                addText(contentStream, "Transaction ID: " + (payment != null ? payment.getTransactionId() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Amount Paid: ₹" + String.format("%.2f", payment != null ? payment.getAmount() : 0.0), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 15;
                addText(contentStream, "Payment Method: " + (payment != null ? payment.getPaymentMethod() : "N/A"), margin, yPosition, PDType1Font.HELVETICA, 10);
                yPosition -= 30;
                
                // Generate QR Code
                String qrData = String.format("BK%d|%s|%s|%s|%s", 
                    booking.getId(), 
                    booking.getSlotNumber(), 
                    vehicleNumber != null ? vehicleNumber : "N/A",
                    booking.getBookingDate() != null ? booking.getBookingDate().format(dateFormatter) : "N/A",
                    payment != null ? payment.getTransactionId() : "N/A");
                
                try {
                    BitMatrix bitMatrix = new com.google.zxing.qrcode.QRCodeWriter().encode(qrData, BarcodeFormat.QR_CODE, 200, 200);
                    ByteArrayOutputStream qrImageStream = new ByteArrayOutputStream();
                    MatrixToImageWriter.writeToStream(bitMatrix, "PNG", qrImageStream);
                    
                    PDImageXObject pdImage = PDImageXObject.createFromByteArray(document, qrImageStream.toByteArray(), "QR");
                    contentStream.drawImage(pdImage, margin, yPosition - 200, 150, 150);
                    yPosition -= 220;
                } catch (WriterException e) {
                    log.error("Error generating QR code", e);
                    addText(contentStream, "QR Code: " + qrData, margin, yPosition, PDType1Font.HELVETICA, 8);
                    yPosition -= 30;
                }
                
                // Footer
                yPosition -= 20;
                addText(contentStream, "Scan QR code at gate for entry", margin, yPosition, PDType1Font.HELVETICA_BOLD, 10);
                yPosition -= 15;
                addText(contentStream, "Generated by ParkEase System", margin, yPosition, PDType1Font.HELVETICA, 10);
            }
            
            document.save(outputStream);
            return outputStream.toByteArray();
        } catch (Exception e) {
            log.error("Error generating parking pass", e);
            return new byte[0];
        }
    }
}