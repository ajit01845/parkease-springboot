package com.parkease.parkease.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
public class ContactMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String phone;

    @Column(name = "booking_id")
    private String bookingId;

    private String category;
    private String subject;

    @Column(columnDefinition = "TEXT")
    private String message;

    private String priority;   // normal, high, urgent

    @Column(name = "attachment_path")
    private String attachmentPath;  // path to uploaded image

    @Column(name = "status")
    private String status = "OPEN";  // OPEN, IN_PROGRESS, RESOLVED, CLOSED

    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "replied_at")
    private LocalDateTime repliedAt;

    // Link to user (optional)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    // ── No-arg constructor ────────────────────────────────────────
    public ContactMessage() {
        this.status = "OPEN";
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.status == null) this.status = "OPEN";
    }

    // ── Getters & Setters ─────────────────────────────────────────
    public Long getId()                           { return id; }
    public void setId(Long id)                    { this.id = id; }

    public String getName()                       { return name; }
    public void setName(String n)                 { this.name = n; }

    public String getEmail()                      { return email; }
    public void setEmail(String e)                { this.email = e; }

    public String getPhone()                      { return phone; }
    public void setPhone(String p)                { this.phone = p; }

    public String getBookingId()                  { return bookingId; }
    public void setBookingId(String b)            { this.bookingId = b; }

    public String getCategory()                   { return category; }
    public void setCategory(String c)             { this.category = c; }

    public String getSubject()                    { return subject; }
    public void setSubject(String s)              { this.subject = s; }

    public String getMessage()                    { return message; }
    public void setMessage(String m)              { this.message = m; }

    public String getPriority()                   { return priority; }
    public void setPriority(String p)             { this.priority = p; }

    public String getAttachmentPath()             { return attachmentPath; }
    public void setAttachmentPath(String a)       { this.attachmentPath = a; }

    public String getStatus()                     { return status; }
    public void setStatus(String s)               { this.status = s; }

    public String getAdminReply()                 { return adminReply; }
    public void setAdminReply(String r)           { this.adminReply = r; }

    public LocalDateTime getCreatedAt()           { return createdAt; }
    public void setCreatedAt(LocalDateTime t)     { this.createdAt = t; }

    public LocalDateTime getRepliedAt()           { return repliedAt; }
    public void setRepliedAt(LocalDateTime t)     { this.repliedAt = t; }

    public User getUser()                         { return user; }
    public void setUser(User u)                   { this.user = u; }
}