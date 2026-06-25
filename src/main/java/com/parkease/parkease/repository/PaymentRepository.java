package com.parkease.parkease.repository;

import com.parkease.parkease.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // ── Payment page ──────────────────────────────────────────────
    List<Payment> findByParkingBookingId(Long bookingId);

    // ── Admin payments list ───────────────────────────────────────
    List<Payment> findAllByOrderByPaymentDateDesc();

    // ── Total revenue ─────────────────────────────────────────────
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.paymentStatus = 'SUCCESS'")
    Double getTotalRevenue();
}