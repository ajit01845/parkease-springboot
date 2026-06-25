package com.parkease.parkease.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    private String username;

    private String mobile;

    @Column(name = "vehicle_number")
    private String vehicleNumber;

    @Column(name = "vehicle_type")
    private String vehicleType;

    @Column(name = "vehicle_model")
    private String vehicleModel;

    @Column(name = "vehicle_color")
    private String vehicleColor;

    @Column(columnDefinition = "VARCHAR(20) DEFAULT 'USER'")
    private String role = "USER";

    // ✅ FIX: isBlocked() was missing — add this field
    @Column(columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean blocked = false;

    @Column(name = "profile_photo")
    private String profilePhoto;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        if (this.role == null) this.role = "USER";
    }

    // ── Getters & Setters ────────────────────────────────────────
    public Long          getId()                       { return id; }
    public void          setId(Long id)                { this.id = id; }

    public String        getName()                     { return name; }
    public void          setName(String name)          { this.name = name; }

    public String        getEmail()                    { return email; }
    public void          setEmail(String email)        { this.email = email; }

    public String        getPassword()                 { return password; }
    public void          setPassword(String password)  { this.password = password; }

    public String        getUsername()                 { return username; }
    public void          setUsername(String username)  { this.username = username; }

    public String        getMobile()                   { return mobile; }
    public void          setMobile(String mobile)      { this.mobile = mobile; }

    public String        getVehicleNumber()            { return vehicleNumber; }
    public void          setVehicleNumber(String v)    { this.vehicleNumber = v; }

    public String        getVehicleType()              { return vehicleType; }
    public void          setVehicleType(String v)      { this.vehicleType = v; }

    public String        getVehicleModel()             { return vehicleModel; }
    public void          setVehicleModel(String v)     { this.vehicleModel = v; }

    public String        getVehicleColor()             { return vehicleColor; }
    public void          setVehicleColor(String v)     { this.vehicleColor = v; }

    public String        getRole()                     { return role; }
    public void          setRole(String role)          { this.role = role; }

    // ✅ FIX: These were missing — isBlocked() and setBlocked()
    public boolean       isBlocked()                   { return blocked; }
    public void          setBlocked(boolean blocked)   { this.blocked = blocked; }

    public String        getProfilePhoto()             { return profilePhoto; }
    public void          setProfilePhoto(String p)     { this.profilePhoto = p; }

    public LocalDateTime getCreatedAt()                { return createdAt; }
    public void          setCreatedAt(LocalDateTime t) { this.createdAt = t; }
} 