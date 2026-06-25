package com.parkease.parkease.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.parkease.parkease.model.Admin;
import com.parkease.parkease.repository.AdminRepository;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/admin")
public class AdminAuthController {

    @Autowired
    private AdminRepository adminRepository;

    // ── GET /admin  →  redirect to login or dashboard ─────────────
    @GetMapping("")
    public String adminRoot(HttpSession session) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        return admin != null ? "redirect:/admin/dashboard" : "redirect:/admin/login";
    }

    // ── GET /admin/login ──────────────────────────────────────────
    @GetMapping("/login")
    public String loginPage(HttpSession session) {
        if (session.getAttribute("loggedInAdmin") != null)
            return "redirect:/admin/dashboard";
        return "admin/admin-login";
    }

    // ── POST /admin/login ─────────────────────────────────────────
    @PostMapping("/login")
    public String processLogin(
            @RequestParam String username,
            @RequestParam String password,
            HttpSession session,
            Model model) {

        Admin admin = adminRepository.findByUsernameOrEmail(username, username);

        if (admin == null || !admin.getPassword().equals(password)) {
            model.addAttribute("error", "Invalid username or password.");
            return "admin/admin-login";
        }

        // FIX: Store BOTH the full object AND the id so all controllers work
        session.setAttribute("loggedInAdmin", admin);
        session.setAttribute("adminId", admin.getId());   // ← ADDED
        session.setMaxInactiveInterval(60 * 60);
        return "redirect:/admin/dashboard";
    }

    // ── GET /admin/logout ─────────────────────────────────────────
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("loggedInAdmin");
        session.removeAttribute("adminId");               // ← ADDED
        session.invalidate();
        return "redirect:/admin/login";
    }
}