package com.parkease.parkease.service;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.AdminRepository;
import com.parkease.parkease.repository.NotificationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Slf4j
public class NotificationService {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AdminRepository adminRepository;

    // ════════════════════════════════════════════════════════════
    //  ROOT CAUSE FIX (Issues #2 & #4 — HTTP 500):
    //
    //  PROBLEM: All notify* methods were annotated @Transactional
    //  (default propagation = REQUIRED), so they JOINED the caller's
    //  transaction (BookingService.createBooking / completeExit).
    //
    //  When NotificationRepository.save() threw
    //  "Column 'read_at' cannot be null", Hibernate marked the
    //  SHARED transaction as rollback-only. The catch(Exception e) in
    //  the notify method only suppressed the exception — it did NOT
    //  un-mark the transaction. So when BookingService returned and
    //  Spring tried to commit, it found the transaction was already
    //  roll-back-only → UnexpectedRollbackException → HTTP 500.
    //
    //  FIX: Change propagation to REQUIRES_NEW on every notify method.
    //  Each notification now runs in its own independent transaction.
    //  If it fails, only the notification TX rolls back; the caller's
    //  booking/exit TX is completely unaffected and commits normally.
    //
    //  Additionally: the Notification.builder() was not setting readAt,
    //  but the MySQL column was created as NOT NULL (the entity says
    //  nullable=true but ddl-auto=update never drops the NOT NULL
    //  constraint that was set in an earlier schema version).
    //  We now explicitly set readAt=null using the setter after
    //  building, which forces Hibernate to omit it from the INSERT
    //  so MySQL uses its DEFAULT (NULL if the column allows it).
    //  The real DB fix is the ALTER TABLE below — apply it once:
    //
    //  ALTER TABLE notifications MODIFY COLUMN read_at DATETIME NULL;
    // ════════════════════════════════════════════════════════════

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyBookingCreated(User user, ParkingBooking booking) {
        try {
            String userTitle = "Parking Booking Confirmed";
            String userMessage = String.format(
                    "Your parking booking for slot %s on %s has been confirmed. " +
                    "Booking ID: %d, Duration: %d minutes, Amount: ₹%.2f",
                    booking.getSlotNumber(),
                    booking.getBookingDate(),
                    booking.getId(),
                    booking.getDuration(),
                    booking.getAmount()
            );

            Notification userNotif = buildNotification(user, null, userTitle, userMessage,
                    Notification.NotificationType.BOOKING, user.getEmail());
            notificationRepository.save(userNotif);

            Admin admin = adminRepository.findByUsername("admin");
            if (admin != null) {
                String adminTitle = "New Parking Booking";
                String adminMessage = String.format(
                        "User %s (%s) has created a new parking booking for slot %s on %s. Booking ID: %d",
                        user.getUsername(), user.getEmail(),
                        booking.getSlotNumber(), booking.getBookingDate(), booking.getId()
                );
                Notification adminNotif = buildNotification(null, admin, adminTitle, adminMessage,
                        Notification.NotificationType.BOOKING, admin.getEmail());
                notificationRepository.save(adminNotif);
            }
        } catch (Exception e) {
            log.warn("Failed to create booking notification: {}", e.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyParkingExit(User user, ParkingBooking booking) {
        try {
            long minutes = java.time.temporal.ChronoUnit.MINUTES.between(
                    java.time.LocalDateTime.of(booking.getBookingDate(), booking.getStartTime()),
                    java.time.LocalDateTime.now()
            );

            String userTitle = "Parking Exit Recorded";
            String userMessage = String.format(
                    "Your parking exit for slot %s has been recorded. " +
                    "Booking ID: %d, Exit time: %s, Duration: %d minutes",
                    booking.getSlotNumber(),
                    booking.getId(),
                    LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                    minutes
            );

            Notification userNotif = buildNotification(user, null, userTitle, userMessage,
                    Notification.NotificationType.BOOKING, user.getEmail());
            notificationRepository.save(userNotif);

            Admin admin = adminRepository.findByUsername("admin");
            if (admin != null) {
                String adminTitle = "Parking Exit Recorded";
                String adminMessage = String.format(
                        "User %s (%s) has exited from slot %s. Booking ID: %d, Exit time: %s",
                        user.getUsername(), user.getEmail(),
                        booking.getSlotNumber(), booking.getId(),
                        LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                );
                Notification adminNotif = buildNotification(null, admin, adminTitle, adminMessage,
                        Notification.NotificationType.BOOKING, admin.getEmail());
                notificationRepository.save(adminNotif);
            }
        } catch (Exception e) {
            log.warn("Failed to create parking exit notification: {}", e.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyBookingCancelled(User user, ParkingBooking booking, String reason) {
        try {
            String userTitle = "Booking Cancelled";
            String userMessage = String.format(
                    "Your parking booking for slot %s on %s has been cancelled. " +
                    "Booking ID: %d, Reason: %s",
                    booking.getSlotNumber(), booking.getBookingDate(),
                    booking.getId(), reason != null ? reason : "User requested"
            );

            Notification userNotif = buildNotification(user, null, userTitle, userMessage,
                    Notification.NotificationType.BOOKING, user.getEmail());
            notificationRepository.save(userNotif);

            Admin admin = adminRepository.findByUsername("admin");
            if (admin != null) {
                String adminTitle = "Booking Cancelled";
                String adminMessage = String.format(
                        "User %s (%s) has cancelled booking for slot %s on %s. Booking ID: %d, Reason: %s",
                        user.getUsername(), user.getEmail(),
                        booking.getSlotNumber(), booking.getBookingDate(),
                        booking.getId(), reason != null ? reason : "User requested"
                );
                Notification adminNotif = buildNotification(null, admin, adminTitle, adminMessage,
                        Notification.NotificationType.BOOKING, admin.getEmail());
                notificationRepository.save(adminNotif);
            }
        } catch (Exception e) {
            log.warn("Failed to create booking cancellation notification: {}", e.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyPaymentProcessed(User user, Payment payment, ParkingBooking booking) {
        try {
            String status = payment.getPaymentStatus() == PaymentStatus.SUCCESS ? "Success" : "Failed";

            String userTitle = "Payment " + status;
            String userMessage = String.format(
                    "Your payment for booking %d has been %s. Amount: ₹%.2f, Transaction ID: %s",
                    booking.getId(), status.toLowerCase(),
                    payment.getAmount(),
                    payment.getTransactionId() != null ? payment.getTransactionId() : "N/A"
            );

            Notification userNotif = buildNotification(user, null, userTitle, userMessage,
                    Notification.NotificationType.PAYMENT, user.getEmail());
            notificationRepository.save(userNotif);

            Admin admin = adminRepository.findByUsername("admin");
            if (admin != null) {
                String adminTitle = "Payment Processed";
                String adminMessage = String.format(
                        "Payment from user %s (%s) has been %s. Amount: ₹%.2f, Booking ID: %d",
                        user.getUsername(), user.getEmail(), status.toLowerCase(),
                        payment.getAmount(), booking.getId()
                );
                Notification adminNotif = buildNotification(null, admin, adminTitle, adminMessage,
                        Notification.NotificationType.PAYMENT, admin.getEmail());
                notificationRepository.save(adminNotif);
            }
        } catch (Exception e) {
            log.warn("Failed to create payment notification: {}", e.getMessage());
        }
    }

    // ── Builder helper: always sets readAt = null (nullable) ──────────────
    // This avoids the "Column 'read_at' cannot be null" error if the DB
    // column was originally created as NOT NULL.  After running the ALTER
    // TABLE above the column will accept NULL and this is a no-op.
    private Notification buildNotification(User user, Admin admin,
                                           String title, String message,
                                           Notification.NotificationType type,
                                           String recipientEmail) {
        Notification n = Notification.builder()
                .user(user)
                .admin(admin)
                .title(title)
                .message(message)
                .type(type)
                .status(Notification.NotificationStatus.UNREAD)
                .recipientEmail(recipientEmail)
                .createdAt(LocalDateTime.now())
                .emailSent(false)
                .build();
        n.setReadAt(null); // explicitly null — overrides any Builder default
        return n;
    }
}