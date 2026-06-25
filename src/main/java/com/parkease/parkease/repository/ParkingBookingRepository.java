package com.parkease.parkease.repository;

import com.parkease.parkease.model.BookingStatus;
import com.parkease.parkease.model.ParkingBooking;
import com.parkease.parkease.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ParkingBookingRepository extends JpaRepository<ParkingBooking, Long> {

    // User bookings
    List<ParkingBooking> findByUserOrderByCreatedAtDesc(User user);

    // Conflict check
    List<ParkingBooking> findByBookingDateAndSlotNumberAndStatusNot(
        LocalDate bookingDate, String slotNumber, BookingStatus status);

    // Live slot map
    List<ParkingBooking> findByBookingDateAndStatusNot(
        LocalDate bookingDate, BookingStatus status);

    // Counts - user
    long countByUser(User user);
    long countByUserAndStatus(User user, BookingStatus status);

    // Cancel / Exit - find booking by ID and user (security check)
    @Query("SELECT b FROM ParkingBooking b WHERE b.id = :id AND b.user = :user")
    Optional<ParkingBooking> findByIdAndUser(@Param("id") Long id, @Param("user") User user);

    // Parking exit
    List<ParkingBooking> findByUserAndBookingDateAndStatusIn(User user, LocalDate bookingDate, List<BookingStatus> statuses);

    // ✅ One-active-booking-per-user rule: find the user's current BOOKED/ACTIVE booking, if any
    Optional<ParkingBooking> findFirstByUserAndStatusInOrderByCreatedAtDesc(User user, List<BookingStatus> statuses);

    // ✅ Admin methods
    long countByStatus(BookingStatus status);
    List<ParkingBooking> findTop5ByOrderByCreatedAtDesc();
    List<ParkingBooking> findTop10ByOrderByCreatedAtDesc();
    List<ParkingBooking> findAllByOrderByCreatedAtDesc();

    // ✅ Completed bookings for today (for parking exit history)
    List<ParkingBooking> findByUserAndBookingDateAndStatus(
        User user, LocalDate bookingDate, BookingStatus status);
}