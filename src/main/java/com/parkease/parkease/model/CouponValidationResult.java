package com.parkease.parkease.model;

// DTO for coupon validation response
public class CouponValidationResult {
    public final boolean valid;
    public final String message;
    public final double discountAmt;
    public final String description;

    public CouponValidationResult(boolean valid, String message, double discountAmt, String description) {
        this.valid = valid;
        this.message = message;
        this.discountAmt = discountAmt;
        this.description = description;
    }
}
