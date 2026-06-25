package com.parkease.parkease.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.parkease.parkease.model.Admin;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Long> {

    // Find admin by username OR email (for login)
    Admin findByUsernameOrEmail(String username, String email);

    // Find by email only
    Admin findByEmail(String email);

    // Find by username only
    Admin findByUsername(String username);
}