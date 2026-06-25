package com.parkease.parkease.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private ParkingBooking parkingBooking;

    @Column(name = "amount", nullable = false)
    private Double amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "payment_date")
    private LocalDateTime paymentDate;

    public Payment() {
        this.paymentStatus = PaymentStatus.PENDING;
    }

    @PrePersist
    public void prePersist() {
        if (this.paymentDate  == null) this.paymentDate  = LocalDateTime.now();
        if (this.paymentStatus == null) this.paymentStatus = PaymentStatus.PENDING;
    }

    // ── Standard getters / setters ───────────────────────────────
    public Long getId()                             { return id; }
    public void setId(Long id)                      { this.id = id; }

    public ParkingBooking getParkingBooking()       { return parkingBooking; }
    public void setParkingBooking(ParkingBooking b) { this.parkingBooking = b; }

    public Double getAmount()                       { return amount; }
    public void setAmount(Double a)                 { this.amount = a; }

    public PaymentStatus getPaymentStatus()         { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus s)   { this.paymentStatus = s; }

    public String getPaymentMethod()                { return paymentMethod; }
    public void setPaymentMethod(String m)          { this.paymentMethod = m; }

    public String getTransactionId()                { return transactionId; }
    public void setTransactionId(String t)          { this.transactionId = t; }

    public LocalDateTime getPaymentDate()           { return paymentDate; }
    public void setPaymentDate(LocalDateTime d)     { this.paymentDate = d; }

    // ── ALIAS getters — admin-payments.html uses these names ─────
    // Template uses: ${p.booking}  →  needs getBooking()
    public ParkingBooking getBooking()              { return parkingBooking; }

    // Template uses: ${p.status}   →  needs getStatus() returning String
    public String getStatus() {
        if (paymentStatus == null) return "PENDING";
        return switch (paymentStatus) {
            case SUCCESS  -> "PAID";
            case PENDING  -> "PENDING";
            case FAILED   -> "FAILED";
            case REFUNDED -> "REFUNDED";
        };
    }

    // Template uses: ${p.paidAt}   →  needs getPaidAt()
    public LocalDateTime getPaidAt()                { return paymentDate; }
}