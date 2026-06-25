package com.parkease.parkease.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "parking_bookings")
public class ParkingBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "booking_date", nullable = false)
    private LocalDate bookingDate;

    @Column(name = "slot_number", nullable = false)
    private String slotNumber;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    // Duration in minutes
    @Column(name = "duration")
    private int duration;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status = BookingStatus.BOOKED;

    @Column(name = "vehicle_number")
    private String vehicleNumber;

    @Column(name = "coupon_code")
    private String couponCode;

    // ✅ ADDED: amount & discount — used by my-bookings.html, dashboard.html, payment.html
    @Column(name = "amount")
    private Double amount = 0.0;

    @Column(name = "discount")
    private Double discount = 0.0;

    @Column(name = "exit_time")
    private LocalDateTime exitTime;

    @Column(name = "actual_duration_minutes")
    private Integer actualDurationMinutes;

    @Column(name = "final_amount")
    private Double finalAmount;

    @Column(name = "base_amount")
    private Double baseAmount;

    @Column(name = "overstay_duration_minutes")
    private Integer overstayDurationMinutes;

    @Column(name = "overstay_amount")
    private Double overstayAmount;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    // ── One-to-One with Payment ──────────────────────────────────
    @OneToOne(mappedBy = "parkingBooking", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Payment payment;

    // ── No-arg constructor for Hibernate ────────────────────────
    public ParkingBooking() {
        this.status    = BookingStatus.BOOKED;
        this.createdAt = LocalDateTime.now();
        this.amount    = 0.0;
        this.discount  = 0.0;
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.status    == null) this.status    = BookingStatus.BOOKED;
        if (this.amount    == null) this.amount    = 0.0;
        if (this.discount  == null) this.discount  = 0.0;
    }

    // ── Getters & Setters ────────────────────────────────────────
    public Long getId()                          { return id; }
    public void setId(Long id)                   { this.id = id; }

    public User getUser()                        { return user; }
    public void setUser(User user)               { this.user = user; }

    public LocalDate getBookingDate()            { return bookingDate; }
    public void setBookingDate(LocalDate d)      { this.bookingDate = d; }

    public String getSlotNumber()                { return slotNumber; }
    public void setSlotNumber(String s)          { this.slotNumber = s; }

    public LocalTime getStartTime()              { return startTime; }
    public void setStartTime(LocalTime t)        { this.startTime = t; }

    public LocalTime getEndTime()                { return endTime; }
    public void setEndTime(LocalTime t)          { this.endTime = t; }

    public int getDuration()                     { return duration; }
    public void setDuration(int d)               { this.duration = d; }

    public BookingStatus getStatus()             { return status; }
    public void setStatus(BookingStatus s)       { this.status = s; }

    public String getVehicleNumber()             { return vehicleNumber; }
    public void setVehicleNumber(String v)       { this.vehicleNumber = v; }

    public String getCouponCode()                { return couponCode; }
    public void setCouponCode(String c)          { this.couponCode = c; }

    // ✅ amount getter/setter
    public Double getAmount()                    { return amount != null ? amount : 0.0; }
    public void setAmount(Double amount)         { this.amount = amount; }

    // ✅ discount getter/setter
    public Double getDiscount()                  { return discount != null ? discount : 0.0; }
    public void setDiscount(Double discount)     { this.discount = discount; }

    public LocalDateTime getExitTime()           { return exitTime; }
    public void setExitTime(LocalDateTime exitTime) { this.exitTime = exitTime; }

    public Integer getActualDurationMinutes()    { return actualDurationMinutes; }
    public void setActualDurationMinutes(Integer actualDurationMinutes) { this.actualDurationMinutes = actualDurationMinutes; }

    public Double getFinalAmount()               { return finalAmount; }
    public void setFinalAmount(Double finalAmount) { this.finalAmount = finalAmount; }

    public Double getBaseAmount()               { return baseAmount; }
    public void setBaseAmount(Double baseAmount) { this.baseAmount = baseAmount; }

    public Integer getOverstayDurationMinutes() { return overstayDurationMinutes; }
    public void setOverstayDurationMinutes(Integer overstayDurationMinutes) { this.overstayDurationMinutes = overstayDurationMinutes; }

    public Double getOverstayAmount()            { return overstayAmount; }
    public void setOverstayAmount(Double overstayAmount) { this.overstayAmount = overstayAmount; }

    public LocalDateTime getCreatedAt()          { return createdAt; }
    public void setCreatedAt(LocalDateTime t)    { this.createdAt = t; }

    public Payment getPayment()                  { return payment; }
    public void setPayment(Payment p)            { this.payment = p; }
}