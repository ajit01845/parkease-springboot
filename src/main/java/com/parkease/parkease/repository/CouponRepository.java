package com.parkease.parkease.repository;

import com.parkease.parkease.model.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, Long> {
    
    Optional<Coupon> findByCode(String code);
    
    List<Coupon> findAllByIsActiveTrueAndValidFromBeforeAndValidUntilAfter(
        LocalDateTime from, LocalDateTime until);
    
    @Query("SELECT c FROM Coupon c WHERE c.isActive = true AND c.usedCount < c.maxUsageCount " +
           "AND c.validFrom <= CURRENT_TIMESTAMP AND c.validUntil >= CURRENT_TIMESTAMP")
    List<Coupon> findAllActiveAndValid();
    
    @Query("SELECT COUNT(c) FROM Coupon c WHERE c.isActive = true")
    Long countActiveCoupons();
    
    List<Coupon> findAllByIsActiveOrderByCreatedAtDesc(Boolean isActive);
}