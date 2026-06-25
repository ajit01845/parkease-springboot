package com.parkease.parkease.controller;

import com.parkease.parkease.model.*;
import com.parkease.parkease.repository.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/user/monthly-pass")
public class MonthlyPassController {

    @Autowired
    private MonthlyPassRepository passRepo;

    // ── Plan amounts ────────────────────────────────────────────
    private static final java.util.Map<String, Double> PLAN_AMOUNTS = java.util.Map.of(
        "BASIC",    999.0,
        "STANDARD", 1799.0,
        "PREMIUM",  2499.0
    );
    private static final java.util.Map<String, Integer> PLAN_DAYS = java.util.Map.of(
        "BASIC",    30,
        "STANDARD", 60,
        "PREMIUM",  90
    );

    // ── GET /user/monthly-pass ──────────────────────────────────
    @GetMapping
    public String viewPasses(HttpSession session, Model model,
                             @RequestParam(required = false) String success,
                             @RequestParam(required = false) String error) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // Active pass — valid today
        Optional<MonthlyPass> activePassOpt = passRepo
            .findTopByUserAndStatusAndEndDateAfterOrderByCreatedAtDesc(
                user, "ACTIVE", LocalDate.now().minusDays(1));

        MonthlyPass activePass = activePassOpt.orElse(null);

        // All passes for history table
        List<MonthlyPass> myPasses = passRepo.findByUserOrderByCreatedAtDesc(user);

        // ── All attributes the template needs ──────────────────
        model.addAttribute("user",       user);
        model.addAttribute("activePass", activePass);   // used by th:if="${activePass != null}"
        model.addAttribute("myPasses",   myPasses);     // used by th:each="pass : ${myPasses}"

        if (success != null) model.addAttribute("success", success);
        if (error   != null) model.addAttribute("error",   error);

        return "monthly-pass";
    }

    // ── POST /user/monthly-pass/buy ─────────────────────────────
    @PostMapping("/buy")
    public String buyPass(
            @RequestParam String planType,
            @RequestParam String vehicleNumber,
            @RequestParam String startDate,
            @RequestParam(required = false) String paymentMethod,
            HttpSession session,
            RedirectAttributes ra) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // Block if already has active pass
        Optional<MonthlyPass> existing = passRepo
            .findTopByUserAndStatusAndEndDateAfterOrderByCreatedAtDesc(
                user, "ACTIVE", LocalDate.now().minusDays(1));
        if (existing.isPresent()) {
            ra.addAttribute("error", "You already have an active pass. Wait for it to expire.");
            return "redirect:/user/monthly-pass";
        }

        // Plan details
        String plan     = planType.toUpperCase();
        double amount   = PLAN_AMOUNTS.getOrDefault(plan, 999.0);
        int    days     = PLAN_DAYS.getOrDefault(plan, 30);
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end   = start.plusDays(days - 1);

        // Build pass
        MonthlyPass pass = new MonthlyPass();
        pass.setUser(user);
        pass.setPlanType(plan);
        pass.setVehicleNumber(vehicleNumber.toUpperCase().trim());
        pass.setStartDate(start);
        pass.setEndDate(end);
        pass.setAmount(amount);
        pass.setPaymentMethod(paymentMethod);
        pass.setStatus("ACTIVE");
        pass.setCreatedAt(java.time.LocalDateTime.now());

        // Save first to get ID, then set passCode
        MonthlyPass saved = passRepo.save(pass);
        saved.setPassCode("PE-" + saved.getId() + "-" + String.format("%04d",
            (int)(Math.random() * 9999)));
        passRepo.save(saved);

        ra.addAttribute("success",
            "✅ " + plan + " Pass activated! Valid from " + start + " to " + end +
            ". Pass Code: " + saved.getPassCode());
        return "redirect:/user/monthly-pass";
    }
}