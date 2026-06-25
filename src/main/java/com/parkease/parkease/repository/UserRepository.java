package com.parkease.parkease.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.parkease.parkease.model.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByMobile(String mobile);
}