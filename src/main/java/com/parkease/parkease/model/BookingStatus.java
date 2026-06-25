package com.parkease.parkease.model;

public enum BookingStatus {
    PENDING,           // legacy
    PENDING_PAYMENT,   // booking created, slot held, payment not yet done
    BOOKED,            // slot held (legacy / monthly pass direct)
    ACTIVE,            // payment done → slot is BOOKED in DB
    COMPLETED,         // user exited → slot AVAILABLE again
    CANCELLED          // user/admin cancelled → slot AVAILABLE again
}