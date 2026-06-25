package com.parkease.parkease.repository;

import com.parkease.parkease.model.Notification;
import com.parkease.parkease.model.User;
import com.parkease.parkease.model.Admin;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    
    Page<Notification> findAllByUserOrderByCreatedAtDesc(User user, Pageable pageable);
    
    Page<Notification> findAllByAdminOrderByCreatedAtDesc(Admin admin, Pageable pageable);
    
    List<Notification> findAllByUserAndStatusOrderByCreatedAtDesc(
        User user, Notification.NotificationStatus status);
    
    Long countByUserAndStatus(User user, Notification.NotificationStatus status);
    
    Long countByAdminAndStatus(Admin admin, Notification.NotificationStatus status);
    
    @Query("SELECT n FROM Notification n WHERE n.emailSent = false AND n.createdAt >= :date")
    List<Notification> findUnsentNotifications(LocalDateTime date);
    
    List<Notification> findAllByRecipientEmailAndEmailSentFalse(String email);
    
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user = :user AND n.status = 'UNREAD'")
    Long countUnreadForUser(User user);
    
    @Query("SELECT n FROM Notification n WHERE n.admin IS NOT NULL AND n.createdAt >= :fromDate " +
           "ORDER BY n.createdAt DESC")
    List<Notification> findAdminNotificationsAfter(LocalDateTime fromDate);
}