package com.parkease.parkease.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // nullable=true because admin-only notifications won't have a user
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id", nullable = true)
    private Admin admin;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private NotificationType type;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private NotificationStatus status = NotificationStatus.UNREAD;
    
    @Column(nullable = false)
    private String recipientEmail;
    
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(nullable = true)
    private LocalDateTime readAt;
    
    @Column(nullable = false)
    @Builder.Default
    private Boolean emailSent = false;
    
    @Column(nullable = true)
    private String relatedEntityId;

    public enum NotificationType {
        BOOKING, PAYMENT, COUPON, SYSTEM, EMAIL, ALERT, REMINDER
    }

    public enum NotificationStatus {
        UNREAD, READ, ARCHIVED, DELETED
    }
}