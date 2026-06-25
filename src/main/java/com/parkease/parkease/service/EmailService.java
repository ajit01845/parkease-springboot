package com.parkease.parkease.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EmailService {
    
    @Autowired
    private JavaMailSender mailSender;
    
    public void sendEmail(String toEmail, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject(subject);
            message.setText(body);
            message.setFrom("parkeasemycar@gmail.com");
            
            mailSender.send(message);
            log.info("Email sent successfully to: " + toEmail);
        } catch (Exception e) {
            log.error("Failed to send email to: " + toEmail, e);
        }
    }
    
    public void sendBookingConfirmation(String email, String bookingId, String slotNumber, 
                                       String startTime, String endTime, Double amount) {
        String subject = "Booking Confirmation - ParkEase";
        String body = "Dear User,\n\n" +
            "Your parking booking has been confirmed!\n\n" +
            "Booking ID: " + bookingId + "\n" +
            "Slot Number: " + slotNumber + "\n" +
            "Start Time: " + startTime + "\n" +
            "End Time: " + endTime + "\n" +
            "Amount: ₹" + amount + "\n\n" +
            "Thank you for using ParkEase!\n" +
            "Best regards,\nParkEase Team";
        
        sendEmail(email, subject, body);
    }
    
    public void sendPaymentConfirmation(String email, String bookingId, String transactionId, Double amount) {
        String subject = "Payment Confirmation - ParkEase";
        String body = "Dear User,\n\n" +
            "Your payment has been successfully processed.\n\n" +
            "Booking ID: " + bookingId + "\n" +
            "Transaction ID: " + transactionId + "\n" +
            "Amount Paid: ₹" + amount + "\n" +
            "Status: CONFIRMED\n\n" +
            "Your parking is now active. Enjoy your parking!\n" +
            "Best regards,\nParkEase Team";
        
        sendEmail(email, subject, body);
    }
    
    public void sendCouponNotification(String email, String couponCode, String description, 
                                       Double discountAmount) {
        String subject = "🎉 New Coupon Available - ParkEase";
        String body = "Dear User,\n\n" +
            "Great news! A new coupon has been activated for you.\n\n" +
            "Coupon Code: " + couponCode + "\n" +
            "Description: " + description + "\n" +
            "Discount: ₹" + discountAmount + " or " + discountAmount + "%\n\n" +
            "Use this coupon on your next booking and get instant discount!\n" +
            "Best regards,\nParkEase Team";
        
        sendEmail(email, subject, body);
    }
    
    public void sendNotificationToAdmin(String adminEmail, String title, String message) {
        String subject = "New Notification - ParkEase Admin Panel";
        String body = "Admin Alert,\n\n" +
            "Title: " + title + "\n" +
            "Message: " + message + "\n\n" +
            "Please log in to your admin panel for more details.\n" +
            "Best regards,\nParkEase System";
        
        sendEmail(adminEmail, subject, body);
    }
    
    public void sendParkingExitReminder(String email, String bookingId, String endTime) {
        String subject = "Parking Exit Reminder - ParkEase";
        String body = "Dear User,\n\n" +
            "Reminder: Your parking duration is ending soon.\n\n" +
            "Booking ID: " + bookingId + "\n" +
            "End Time: " + endTime + "\n\n" +
            "Please exit the parking area on time to avoid extra charges.\n" +
            "Best regards,\nParkEase Team";
        
        sendEmail(email, subject, body);
    }
    
    public void sendMonthlyPassActivation(String email, String passId, String expiryDate) {
        String subject = "Monthly Pass Activated - ParkEase";
        String body = "Dear User,\n\n" +
            "Your monthly parking pass has been activated!\n\n" +
            "Pass ID: " + passId + "\n" +
            "Valid Until: " + expiryDate + "\n" +
            "Benefits: Unlimited parking access in all locations\n\n" +
            "Enjoy unlimited parking with ParkEase!\n" +
            "Best regards,\nParkEase Team";
        
        sendEmail(email, subject, body);
    }
}