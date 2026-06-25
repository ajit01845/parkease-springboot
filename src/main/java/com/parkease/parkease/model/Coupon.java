package com.parkease.parkease.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "coupons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Coupon {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String code;
    
    @Column(nullable = false)
    private String description;
    
    @Column(nullable = false)
    private BigDecimal discountAmount;
    
    @Column(nullable = false)
    private Integer discountPercentage;
    
    @Column(nullable = false)
    private Integer maxUsageCount;
    
    @Column(nullable = false)
    @Builder.Default
    private Integer usedCount = 0;
    
    @Column(nullable = false)
    private LocalDateTime validFrom;
    
    @Column(nullable = false)
    private LocalDateTime validUntil;
    
    @Column(nullable = false)
    @Builder.Default
    private Boolean isActive = true;
    
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
    
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(validUntil) || usedCount >= maxUsageCount || !isActive;
    }
    
    public boolean isValid() {
        LocalDateTime now = LocalDateTime.now();
        return !isExpired() && isActive && now.isAfter(validFrom) && now.isBefore(validUntil);
    }
}