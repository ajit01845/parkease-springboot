package com.parkease.parkease.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import com.parkease.parkease.model.User;

import jakarta.servlet.http.HttpSession;

@Controller
public class HomeController {

    // ✅ NO "/" here → conflict removed

    @GetMapping("/home")
    public String homePage(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");

        if (user != null) {
            return "redirect:/user/dashboard";
        }

        return "home";
    }

    @GetMapping("/about")
    public String about() {
        return "home";
    }

    @GetMapping("/contact")
    public String contact(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");

        if (user != null) {
            return "redirect:/user/contact";
        }

        return "redirect:/login";
    }
}