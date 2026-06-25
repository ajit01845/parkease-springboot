package com.parkease.parkease.controller;

import com.parkease.parkease.model.User;
import com.parkease.parkease.repository.UserRepository;
import com.parkease.parkease.service.EmailService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Controller
public class AuthController {

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private EmailService emailService;

    // ── In-memory OTP stores (use Redis/DB in production) ──────────
    // Key: email,  Value: [otp, expiry]
    private final ConcurrentHashMap<String, OtpEntry> forgotOtpStore = new ConcurrentHashMap<>();
    // Key: mobile, Value: [otp, expiry]
    private final ConcurrentHashMap<String, OtpEntry> mobileOtpStore = new ConcurrentHashMap<>();

    private static class OtpEntry {
        final String otp;
        final LocalDateTime expiry;
        OtpEntry(String otp, int validMinutes) {
            this.otp = otp;
            this.expiry = LocalDateTime.now().plusMinutes(validMinutes);
        }
        boolean isExpired() { return LocalDateTime.now().isAfter(expiry); }
    }

    private String generateOTP() {
        SecureRandom rnd = new SecureRandom();
        return String.format("%06d", rnd.nextInt(1_000_000));
    }

    // ── ROOT ────────────────────────────────────────────────────────
    @GetMapping("/")
    public String home(HttpSession session) {
        return session.getAttribute("loggedInUser") != null
               ? "redirect:/user/dashboard" : "home";
    }

    // ── LOGIN PAGE ──────────────────────────────────────────────────
    @GetMapping("/login")
    public String loginPage(HttpSession session, @RequestParam(required = false) String registered, Model model) {
        if (session.getAttribute("loggedInUser") != null) return "redirect:/user/dashboard";
        if ("true".equals(registered))
            model.addAttribute("success", "Account created! Please sign in.");
        return "login";
    }

    // ── LOGIN PROCESS ───────────────────────────────────────────────
    @PostMapping("/login")
    public String processLogin(@RequestParam String email,
                               @RequestParam String password,
                               HttpSession session, Model model) {
        Optional<User> opt = userRepo.findByEmail(email);
        if (opt.isEmpty() || !opt.get().getPassword().equals(password)) {
            model.addAttribute("error", "Invalid email or password.");
            return "login";
        }
        User user = opt.get();
        if (user.isBlocked()) {
            model.addAttribute("error", "Your account has been blocked. Contact support.");
            return "login";
        }
        session.setAttribute("loggedInUser", user);
        session.setAttribute("userId", user.getId());
        session.setMaxInactiveInterval(3600);
        return "redirect:/user/dashboard";
    }

    // ── REGISTER PAGE ───────────────────────────────────────────────
    @GetMapping("/register")
    public String registerPage() { return "register"; }

    @PostMapping("/register")
    public String processRegister(@RequestParam String name,
                                  @RequestParam String email,
                                  @RequestParam String password,
                                  @RequestParam String confirmPassword,
                                  @RequestParam String vehicleNumber,
                                  Model model) {
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match.");
            return "register";
        }
        if (userRepo.findByEmail(email).isPresent()) {
            model.addAttribute("error", "Email already registered.");
            return "register";
        }
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(password);
        user.setVehicleNumber(vehicleNumber);
        userRepo.save(user);
        return "redirect:/login?registered=true";
    }

    // ── LOGOUT ──────────────────────────────────────────────────────
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("loggedInUser");
        session.removeAttribute("userId");
        session.invalidate();
        return "redirect:/login";
    }

    // ════════════════════════════════════════════════════════════════
    //  FORGOT PASSWORD — REST APIs (called by login.html JS)
    // ════════════════════════════════════════════════════════════════

    @GetMapping("/user/forgot-password/send-otp")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sendForgotOTP(@RequestParam String email) {
        Map<String, Object> res = new HashMap<>();
        Optional<User> opt = userRepo.findByEmail(email.trim().toLowerCase());
        if (opt.isEmpty()) {
            res.put("success", false);
            res.put("message", "No account found with this email address.");
            return ResponseEntity.ok(res);
        }
        String otp = generateOTP();
        forgotOtpStore.put(email.trim().toLowerCase(), new OtpEntry(otp, 10));
        // Send via email
        emailService.sendEmail(
            email.trim(),
            "ParkEase – Password Reset OTP",
            "Hello " + opt.get().getName() + ",\n\n"
            + "Your OTP to reset your ParkEase password is:\n\n"
            + "  " + otp + "\n\n"
            + "This OTP is valid for 10 minutes.\n"
            + "If you did not request this, please ignore this email.\n\n"
            + "– ParkEase Team"
        );
        res.put("success", true);
        res.put("message", "OTP sent successfully.");
        return ResponseEntity.ok(res);
    }

    @GetMapping("/user/forgot-password/verify-otp")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> verifyForgotOTP(@RequestParam String email,
                                                                @RequestParam String otp) {
        Map<String, Object> res = new HashMap<>();
        String key = email.trim().toLowerCase();
        OtpEntry entry = forgotOtpStore.get(key);
        if (entry == null || entry.isExpired() || !entry.otp.equals(otp.trim())) {
            res.put("success", false);
            res.put("message", "Invalid or expired OTP.");
            return ResponseEntity.ok(res);
        }
        res.put("success", true);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/user/forgot-password/reset")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        String email = (body.getOrDefault("email", "")).trim().toLowerCase();
        String otp   = (body.getOrDefault("otp",   "")).trim();
        String newPw = body.getOrDefault("newPassword", "");

        OtpEntry entry = forgotOtpStore.get(email);
        if (entry == null || entry.isExpired() || !entry.otp.equals(otp)) {
            res.put("success", false);
            res.put("message", "Session expired. Please request a new OTP.");
            return ResponseEntity.ok(res);
        }
        if (newPw.length() < 6) {
            res.put("success", false);
            res.put("message", "Password must be at least 6 characters.");
            return ResponseEntity.ok(res);
        }
        Optional<User> opt = userRepo.findByEmail(email);
        if (opt.isEmpty()) {
            res.put("success", false);
            res.put("message", "User not found.");
            return ResponseEntity.ok(res);
        }
        User user = opt.get();
        user.setPassword(newPw);
        userRepo.save(user);
        forgotOtpStore.remove(email);
        res.put("success", true);
        return ResponseEntity.ok(res);
    }

    // ════════════════════════════════════════════════════════════════
    //  MOBILE OTP LOGIN — REST APIs (called by login.html JS)
    // ════════════════════════════════════════════════════════════════

    @GetMapping("/auth/otp/send")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> sendMobileOTP(@RequestParam String mobile) {
        Map<String, Object> res = new HashMap<>();
        // Clean mobile: keep digits only, expect 10 digits after +91
        String digits = mobile.replaceAll("[^0-9]", "");
        if (digits.startsWith("91")) digits = digits.substring(2);
        if (digits.length() != 10) {
            res.put("success", false);
            res.put("message", "Invalid mobile number.");
            return ResponseEntity.ok(res);
        }
        // Check if mobile is registered
        // (Add findByMobile to UserRepository for production)
        String otp = generateOTP();
        mobileOtpStore.put(digits, new OtpEntry(otp, 5));
        // TODO: Integrate SMS provider (Twilio / MSG91 / Fast2SMS)
        // For now: log for development
        System.out.println("[DEV] Mobile OTP for " + digits + " : " + otp);
        res.put("success", true);
        res.put("message", "OTP sent.");
        return ResponseEntity.ok(res);
    }

    @PostMapping("/auth/otp/verify")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> verifyMobileOTP(@RequestBody Map<String, String> body,
                                                                HttpSession session) {
        Map<String, Object> res = new HashMap<>();
        String mobile = (body.getOrDefault("mobile", "")).replaceAll("[^0-9]", "");
        if (mobile.startsWith("91")) mobile = mobile.substring(2);
        String otp = (body.getOrDefault("otp", "")).trim();

        OtpEntry entry = mobileOtpStore.get(mobile);
        if (entry == null || entry.isExpired() || !entry.otp.equals(otp)) {
            res.put("success", false);
            res.put("message", "Invalid or expired OTP.");
            return ResponseEntity.ok(res);
        }
        mobileOtpStore.remove(mobile);
        // Find user by mobile (you need findByMobile in UserRepository)
        // For now: mark session as OTP-authenticated for registered number
        res.put("success", true);
        return ResponseEntity.ok(res);
    }
}