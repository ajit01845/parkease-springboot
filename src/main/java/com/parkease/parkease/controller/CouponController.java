package com.parkease.parkease.controller;

import com.parkease.parkease.model.Coupon;
import com.parkease.parkease.repository.CouponRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import lombok.extern.slf4j.Slf4j;
import jakarta.servlet.http.HttpSession;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/admin/coupons")
@Slf4j
public class CouponController {

    @Autowired
    private CouponRepository couponRepository;

    private boolean isAdminLoggedIn(HttpSession session) {
        return session.getAttribute("loggedInAdmin") != null;
    }

    // ─── LIST ─────────────────────────────────────────────────────
    @GetMapping
    public String getCoupons(Model model, Pageable pageable, HttpSession session,
                             @RequestParam(required = false) String success,
                             @RequestParam(required = false) String error) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";

        List<Coupon> allCoupons = couponRepository.findAll();
        int total = allCoupons.size();
        int start = (int) pageable.getOffset();
        int end   = Math.min(start + pageable.getPageSize(), total);
        int safeStart = Math.min(start, total == 0 ? 0 : total);
        int safeEnd   = Math.max(safeStart, Math.min(end, total));
        Page<Coupon> page = new PageImpl<>(allCoupons.subList(safeStart, safeEnd), pageable, total);

        model.addAttribute("coupons",       page);
        model.addAttribute("totalCoupons",  couponRepository.count());
        model.addAttribute("activeCoupons", couponRepository.countActiveCoupons());
        model.addAttribute("admin",         session.getAttribute("loggedInAdmin"));
        if (success != null) model.addAttribute("success", success);
        if (error   != null) model.addAttribute("error",   error);
        return "admin/coupon-management";
    }

    // ─── CREATE FORM ──────────────────────────────────────────────
    @GetMapping("/create")
    public String showCreateForm(Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        model.addAttribute("coupon", new Coupon());
        model.addAttribute("admin",  session.getAttribute("loggedInAdmin"));
        return "admin/coupon-create";
    }

    // ─── SAVE NEW ─────────────────────────────────────────────────
    // FIX: @ModelAttribute can't bind datetime-local string to LocalDateTime automatically.
    //      Use explicit @RequestParam with @DateTimeFormat instead.
    @PostMapping("/create")
    public String createCoupon(
            @RequestParam String code,
            @RequestParam String description,
            @RequestParam BigDecimal discountAmount,
            @RequestParam Integer discountPercentage,
            @RequestParam Integer maxUsageCount,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime validFrom,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime validUntil,
            @RequestParam(defaultValue = "true") Boolean isActive,
            HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        try {
            // Check duplicate code
            if (couponRepository.findByCode(code.toUpperCase().trim()).isPresent()) {
                return "redirect:/admin/coupons?error=Coupon+code+" + code + "+already+exists";
            }
            Coupon coupon = new Coupon();
            coupon.setCode(code.toUpperCase().trim());
            coupon.setDescription(description.trim());
            coupon.setDiscountAmount(discountAmount);
            coupon.setDiscountPercentage(discountPercentage);
            coupon.setMaxUsageCount(maxUsageCount);
            coupon.setValidFrom(validFrom);
            coupon.setValidUntil(validUntil);
            coupon.setIsActive(isActive);
            coupon.setUsedCount(0);
            coupon.setCreatedAt(LocalDateTime.now());
            coupon.setUpdatedAt(LocalDateTime.now());
            couponRepository.save(coupon);
            log.info("Coupon created: {}", coupon.getCode());
            return "redirect:/admin/coupons?success=Coupon+created+successfully";
        } catch (Exception e) {
            log.error("Error creating coupon", e);
            return "redirect:/admin/coupons?error=Failed+to+create+coupon";
        }
    }

    // ─── EDIT FORM ────────────────────────────────────────────────
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        Optional<Coupon> coupon = couponRepository.findById(id);
        if (coupon.isPresent()) {
            model.addAttribute("coupon",  coupon.get());
            model.addAttribute("admin",   session.getAttribute("loggedInAdmin"));
            model.addAttribute("isEdit",  true);
            return "admin/coupon-create";
        }
        return "redirect:/admin/coupons?error=Coupon+not+found";
    }

    // ─── UPDATE ───────────────────────────────────────────────────
    @PostMapping("/edit/{id}")
    public String updateCoupon(
            @PathVariable Long id,
            @RequestParam String description,
            @RequestParam BigDecimal discountAmount,
            @RequestParam Integer discountPercentage,
            @RequestParam Integer maxUsageCount,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime validFrom,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime validUntil,
            @RequestParam(defaultValue = "true") Boolean isActive,
            HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        try {
            Optional<Coupon> existing = couponRepository.findById(id);
            if (existing.isPresent()) {
                Coupon c = existing.get();
                c.setDescription(description.trim());
                c.setDiscountAmount(discountAmount);
                c.setDiscountPercentage(discountPercentage);
                c.setMaxUsageCount(maxUsageCount);
                c.setValidFrom(validFrom);
                c.setValidUntil(validUntil);
                c.setIsActive(isActive);
                c.setUpdatedAt(LocalDateTime.now());
                couponRepository.save(c);
                return "redirect:/admin/coupons?success=Coupon+updated+successfully";
            }
        } catch (Exception e) {
            log.error("Error updating coupon", e);
        }
        return "redirect:/admin/coupons?error=Failed+to+update+coupon";
    }

    // ─── DELETE ───────────────────────────────────────────────────
    @PostMapping("/delete/{id}")
    public String deleteCoupon(@PathVariable Long id, HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        try {
            couponRepository.deleteById(id);
            return "redirect:/admin/coupons?success=Coupon+deleted+successfully";
        } catch (Exception e) {
            log.error("Error deleting coupon", e);
            return "redirect:/admin/coupons?error=Failed+to+delete+coupon";
        }
    }

    // ─── TOGGLE ACTIVE ────────────────────────────────────────────
    @PostMapping("/toggle/{id}")
    public String toggleCoupon(@PathVariable Long id, HttpSession session) {
        if (!isAdminLoggedIn(session)) return "redirect:/admin/login";
        try {
            Optional<Coupon> coupon = couponRepository.findById(id);
            if (coupon.isPresent()) {
                Coupon c = coupon.get();
                c.setIsActive(!c.getIsActive());
                c.setUpdatedAt(LocalDateTime.now());
                couponRepository.save(c);
                return "redirect:/admin/coupons?success=Coupon+status+updated";
            }
        } catch (Exception e) {
            log.error("Error toggling coupon", e);
        }
        return "redirect:/admin/coupons?error=Failed+to+update+coupon+status";
    }

    // ─── VALIDATE (AJAX) ─────────────────────────────────────────
    @PostMapping("/validate")
    @ResponseBody
    public String validateCoupon(@RequestParam String code) {
        Optional<Coupon> coupon = couponRepository.findByCode(code.toUpperCase().trim());
        if (coupon.isPresent() && coupon.get().isValid()) {
            Coupon c = coupon.get();
            return "valid:" + c.getDiscountAmount() + ":" + c.getDiscountPercentage();
        }
        return "invalid";
    }
}