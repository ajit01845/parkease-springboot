package com.parkease.parkease.repository;

import com.parkease.parkease.model.MonthlyPass;
import com.parkease.parkease.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MonthlyPassRepository extends JpaRepository<MonthlyPass, Long> {

    // Get active pass for a user
    Optional<MonthlyPass> findTopByUserAndStatusOrderByCreatedAtDesc(User user, String status);

    // All passes for a user
    List<MonthlyPass> findByUserOrderByCreatedAtDesc(User user);

    // Check if pass is still valid
    Optional<MonthlyPass> findTopByUserAndStatusAndEndDateAfterOrderByCreatedAtDesc(
        User user, String status, LocalDate today);

    // Admin — all passes
    List<MonthlyPass> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}