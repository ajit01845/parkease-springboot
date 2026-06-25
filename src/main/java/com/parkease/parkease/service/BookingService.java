package com.parkease.parkease.service;

import com.parkease.parkease.dto.SlotDTO;
import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BookingService {

    @Autowired private ParkingSlotRepository    slotRepository;
    @Autowired private ParkingBookingRepository  bookingRepository;
    @Autowired private MonthlyPassRepository     passRepository;
    @Autowired private PaymentRepository         paymentRepository;
    @Autowired private CouponRepository          couponRepository;
    @Autowired private NotificationService       notificationService;

    // Statuses that mean "user has an ongoing booking"
    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING_PAYMENT, BookingStatus.BOOKED, BookingStatus.ACTIVE);

    // ── Slot reads ───────────────────────────────────────────────────
    public List<ParkingSlot> getAllSlots() {
        return slotRepository.findAllByOrderBySlotNumberAsc();
    }
    public List<SlotDTO> getAllSlotDTOs() {
        return getAllSlots().stream().map(SlotDTO::from).collect(Collectors.toList());
    }

    // ── Active booking check ─────────────────────────────────────────
    public Optional<ParkingBooking> getActiveBooking(User user) {
        return bookingRepository.findFirstByUserAndStatusInOrderByCreatedAtDesc(user, ACTIVE_STATUSES);
    }
    public boolean hasActiveBooking(User user) {
        return getActiveBooking(user).isPresent();
    }

    // ── Monthly pass ─────────────────────────────────────────────────
    public Optional<MonthlyPass> getActivePass(User user) {
        return passRepository.findTopByUserAndStatusAndEndDateAfterOrderByCreatedAtDesc(
                user, "ACTIVE", LocalDate.now().minusDays(1));
    }

    // ── Pricing ──────────────────────────────────────────────────────
    public static double calculateAmount(int minutes) {
        double hours = minutes / 60.0;
        if (hours >= 8) return 200;
        if (hours <= 1) return 40;
        return Math.round(40 + (hours - 1) * 30);
    }

    // ── Outcome wrapper ──────────────────────────────────────────────
    public static class BookingOutcome {
        public final boolean success;
        public final String  message;
        public final boolean monthlyPassApplied;
        public final Long    bookingId;

        public BookingOutcome(boolean success, String message,
                              boolean monthlyPassApplied, Long bookingId) {
            this.success            = success;
            this.message            = message;
            this.monthlyPassApplied = monthlyPassApplied;
            this.bookingId          = bookingId;
        }
        public static BookingOutcome failure(String msg) {
            return new BookingOutcome(false, msg, false, null);
        }
    }

    // ════════════════════════════════════════════════════════════════
    //  CREATE BOOKING
    //
    //  Flow:
    //    1. Validate user has no ongoing booking
    //    2. Lock slot (pessimistic write lock)
    //    3. Parse & validate date/time
    //    4. Apply coupon (optional)
    //    5a. Monthly Pass  → slot = BOOKED,  booking = ACTIVE,  payment created immediately
    //    5b. Normal flow   → slot = BOOKED,  booking = PENDING_PAYMENT, no payment yet
    //        (slot is held so nobody else can take it while user is on payment page)
    //    6. After payment  → booking = ACTIVE  (handled by PaymentController)
    // ════════════════════════════════════════════════════════════════
    @Transactional
    public BookingOutcome createBooking(User user,
                                       String bookingDateStr,
                                       String vehicleNumber,
                                       String startTimeStr,
                                       String endTimeStr,
                                       String slotNumber,
                                       String couponCode) {

        // ── 1. One active/pending booking per user ───────────────────
        if (hasActiveBooking(user)) {
            return BookingOutcome.failure(
                    "Please complete or cancel your current booking before making a new one.");
        }

        if (slotNumber == null || slotNumber.isBlank()) {
            return BookingOutcome.failure("Please select a parking slot.");
        }

        // ── 2. Lock slot ─────────────────────────────────────────────
        ParkingSlot slot = slotRepository
                .findBySlotNumberForUpdate(slotNumber.trim().toUpperCase())
                .orElse(null);
        if (slot == null) {
            return BookingOutcome.failure("Selected slot does not exist.");
        }
        if (!slot.isSelectable()) {
            return BookingOutcome.failure(
                    "Slot " + slot.getSlotNumber() + " is " + slot.getStatus() +
                    " — please choose another slot.");
        }

        // ── 3. Parse date & time ─────────────────────────────────────
        LocalDate date;
        LocalTime start, end;
        try {
            date  = LocalDate.parse(bookingDateStr);
            start = LocalTime.parse(startTimeStr);
            end   = LocalTime.parse(endTimeStr);
        } catch (Exception ex) {
            return BookingOutcome.failure("Invalid date or time. Please try again.");
        }

        int minutes = (int) ChronoUnit.MINUTES.between(start, end);
        if (minutes <= 0) {
            return BookingOutcome.failure("End time must be after start time.");
        }

        double amount = calculateAmount(minutes);

        // ── 4. Coupon ────────────────────────────────────────────────
        double finalAmount = amount;
        double discount    = 0.0;
        String appliedCode = null;

        if (couponCode != null && !couponCode.isBlank()) {
            Optional<Coupon> couponOpt = couponRepository
                    .findByCode(couponCode.toUpperCase().trim());
            if (couponOpt.isEmpty()) {
                return BookingOutcome.failure("Coupon code '" + couponCode + "' not found.");
            }
            Coupon coupon = couponOpt.get();
            if (!coupon.isValid()) {
                return BookingOutcome.failure("Coupon '" + couponCode + "' is expired or invalid.");
            }
            if (coupon.getDiscountPercentage() != null && coupon.getDiscountPercentage() > 0) {
                discount = amount * (coupon.getDiscountPercentage() / 100.0);
            } else if (coupon.getDiscountAmount() != null &&
                       coupon.getDiscountAmount().doubleValue() > 0) {
                discount = coupon.getDiscountAmount().doubleValue();
            }
            finalAmount  = Math.max(0, amount - discount);
            appliedCode  = coupon.getCode();
            coupon.setUsedCount(coupon.getUsedCount() + 1);
            couponRepository.save(coupon);
        }

        // ── Build booking ────────────────────────────────────────────
        ParkingBooking booking = new ParkingBooking();
        booking.setUser(user);
        booking.setBookingDate(date);
        booking.setSlotNumber(slot.getSlotNumber());
        booking.setStartTime(start);
        booking.setEndTime(end);
        booking.setDuration(minutes);
        booking.setVehicleNumber(vehicleNumber.toUpperCase().trim());
        booking.setAmount(finalAmount);
        booking.setDiscount(discount);
        if (appliedCode != null) booking.setCouponCode(appliedCode);

        // ── 5a. Monthly Pass → skip payment ─────────────────────────
        boolean passApplied = getActivePass(user).isPresent();
        if (passApplied) {
            slot.setStatus(ParkingSlot.BOOKED);
            slotRepository.save(slot);

            booking.setAmount(0.0);
            booking.setStatus(BookingStatus.ACTIVE);
            ParkingBooking saved = bookingRepository.save(booking);

            Payment payment = new Payment();
            payment.setParkingBooking(saved);
            payment.setAmount(0.0);
            payment.setPaymentMethod("MONTHLY_PASS");
            payment.setPaymentStatus(PaymentStatus.SUCCESS);
            payment.setTransactionId("MP-" +
                    UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            payment.setPaymentDate(LocalDateTime.now());
            paymentRepository.save(payment);

            saved.setPayment(payment);
            bookingRepository.save(saved);

            try { notificationService.notifyBookingCreated(user, saved); }
            catch (Exception e) {
                System.err.println("[BookingService] Notification failed: " + e.getMessage());
            }

            return new BookingOutcome(true,
                    "Monthly Pass applied — Slot " + slot.getSlotNumber() +
                    " confirmed. No payment required.",
                    true, saved.getId());
        }

        // ── 5b. Normal flow → hold slot, wait for payment ────────────
        //   Slot is marked BOOKED so no one else can pick it.
        //   Booking is PENDING_PAYMENT so user is shown the payment page.
        slot.setStatus(ParkingSlot.BOOKED);
        slotRepository.save(slot);

        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        ParkingBooking saved = bookingRepository.save(booking);

        return new BookingOutcome(true, null, false, saved.getId());
    }

    // ════════════════════════════════════════════════════════════════
    //  Confirm payment — called by PaymentController after success
    //  Booking PENDING_PAYMENT → ACTIVE
    // ════════════════════════════════════════════════════════════════
    @Transactional
    public void confirmPayment(ParkingBooking booking, Payment payment) {
        booking.setStatus(BookingStatus.ACTIVE);
        booking.setPayment(payment);
        bookingRepository.save(booking);
        // slot is already BOOKED from createBooking — no change needed
    }

    // ════════════════════════════════════════════════════════════════
    //  Release slot for PENDING_PAYMENT bookings that are cancelled
    // ════════════════════════════════════════════════════════════════
    @Transactional
    public boolean cancelPendingPayment(Long bookingId, User user) {
        Optional<ParkingBooking> opt = bookingRepository.findByIdAndUser(bookingId, user);
        if (opt.isEmpty()) return false;

        ParkingBooking booking = opt.get();
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT &&
            booking.getStatus() != BookingStatus.BOOKED) return false;

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        releaseSlot(booking.getSlotNumber());
        return true;
    }

    // ════════════════════════════════════════════════════════════════
    //  Parking Exit
    // ════════════════════════════════════════════════════════════════
    @Transactional
    public boolean completeExit(Long bookingId, User user) {
        try {
            Optional<ParkingBooking> opt = bookingRepository.findByIdAndUser(bookingId, user);
            if (opt.isEmpty()) return false;

            ParkingBooking booking = opt.get();
            if (booking.getStatus() == BookingStatus.CANCELLED ||
                booking.getStatus() == BookingStatus.COMPLETED) return false;

            LocalDateTime now = LocalDateTime.now();
            booking.setExitTime(now);

            LocalDateTime plannedStart =
                    LocalDateTime.of(booking.getBookingDate(), booking.getStartTime());
            LocalDateTime plannedEnd =
                    LocalDateTime.of(booking.getBookingDate(), booking.getEndTime());

            long actualMinutes = ChronoUnit.MINUTES.between(plannedStart, now);
            if (actualMinutes < 0) actualMinutes = 0;
            booking.setActualDurationMinutes((int) actualMinutes);

            // Overstay detection
            long bookedMinutes = ChronoUnit.MINUTES.between(plannedStart, plannedEnd);
            long overstayMinutes = actualMinutes - bookedMinutes;
            
            if (overstayMinutes > 0) {
                booking.setOverstayDurationMinutes((int) overstayMinutes);
                double baseAmount = calculateAmount((int) bookedMinutes);
                double overstayAmount = calculateAmount((int) overstayMinutes);
                booking.setBaseAmount(baseAmount);
                booking.setOverstayAmount(overstayAmount);
                booking.setFinalAmount(baseAmount + overstayAmount);
            } else {
                booking.setOverstayDurationMinutes(0);
                booking.setBaseAmount(calculateAmount((int) actualMinutes));
                booking.setOverstayAmount(0.0);
                booking.setFinalAmount(booking.getBaseAmount());
            }

            booking.setStatus(BookingStatus.COMPLETED);
            bookingRepository.save(booking);
            releaseSlot(booking.getSlotNumber());

            try { notificationService.notifyParkingExit(user, booking); }
            catch (Exception e) {
                System.err.println("[BookingService] Exit notification failed: " + e.getMessage());
            }
            return true;
        } catch (Exception ex) {
            System.err.println("[BookingService] completeExit failed: " + ex);
            ex.printStackTrace();
            return false;
        }
    }

    public List<ParkingBooking> getCompletedToday(User user) {
        return bookingRepository.findByUserAndBookingDateAndStatusIn(
                user, LocalDate.now(), List.of(BookingStatus.COMPLETED));
    }

    // ════════════════════════════════════════════════════════════════
    //  Cancel booking
    // ════════════════════════════════════════════════════════════════
    @Transactional
    public boolean cancelBooking(Long bookingId, User user) {
        Optional<ParkingBooking> opt = bookingRepository.findByIdAndUser(bookingId, user);
        if (opt.isEmpty()) return false;

        ParkingBooking booking = opt.get();
        if (booking.getStatus() == BookingStatus.CANCELLED ||
            booking.getStatus() == BookingStatus.COMPLETED) return false;

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        releaseSlot(booking.getSlotNumber());

        try { notificationService.notifyBookingCancelled(user, booking, "User requested cancellation"); }
        catch (Exception e) {
            System.err.println("[BookingService] Cancel notification failed: " + e.getMessage());
        }
        return true;
    }

    // ── Release slot back to AVAILABLE ──────────────────────────────
    public void releaseSlot(String slotNumber) {
        slotRepository.findBySlotNumber(slotNumber).ifPresent(slot -> {
            if (ParkingSlot.BOOKED.equals(slot.getStatus())) {
                slot.setStatus(ParkingSlot.AVAILABLE);
                slotRepository.save(slot);
            }
        });
    }
}