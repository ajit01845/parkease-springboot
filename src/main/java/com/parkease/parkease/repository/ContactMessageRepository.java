package com.parkease.parkease.repository;

import com.parkease.parkease.model.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {

    // Admin — all messages newest first
    List<ContactMessage> findAllByOrderByCreatedAtDesc();

    // Filter by status
    List<ContactMessage> findByStatusOrderByCreatedAtDesc(String status);

    // Count open tickets
    long countByStatus(String status);

    // Count urgent
    long countByPriority(String priority);

    // User's own messages
    List<ContactMessage> findByEmailOrderByCreatedAtDesc(String email);
}