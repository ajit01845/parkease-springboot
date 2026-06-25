package com.parkease.parkease.controller;

import com.parkease.parkease.model.Notification;
import com.parkease.parkease.model.User;
import com.parkease.parkease.model.Admin;
import com.parkease.parkease.repository.NotificationRepository;
import com.parkease.parkease.repository.UserRepository;
import com.parkease.parkease.repository.AdminRepository;
import com.parkease.parkease.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.Optional;

@Controller
@RequestMapping
@Slf4j
public class NotificationController {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AdminRepository adminRepository;
    @Autowired private EmailService emailService;

    // ════════════════════════ USER NOTIFICATIONS ════════════════════════

    @GetMapping("/user/notifications")
    public String getUserNotifications(Model model, Pageable pageable, HttpSession session) {
        try {
            // FIX: was getAttribute("userId") — auth stores "loggedInUser" (User object)
            User user = (User) session.getAttribute("loggedInUser");
            if (user == null) return "redirect:/login";

            Page<Notification> notifications = notificationRepository
                    .findAllByUserOrderByCreatedAtDesc(user, pageable);
            Long unreadCount = notificationRepository.countByUserAndStatus(
                    user, Notification.NotificationStatus.UNREAD);

            model.addAttribute("notifications", notifications);
            model.addAttribute("unreadCount", unreadCount);
            model.addAttribute("totalNotifications",
                    notificationRepository.findAllByUserOrderByCreatedAtDesc(user, Pageable.unpaged()).getTotalElements());
            model.addAttribute("user", user);
            return "notifications";   // templates/notifications.html  (user-side)
        } catch (Exception e) {
            log.error("Error loading user notifications", e);
            return "redirect:/user/dashboard?error=Failed+to+load+notifications";
        }
    }

    @PostMapping("/user/notification/{id}/read")
    public String markAsRead(@PathVariable Long id, HttpSession session) {
        try {
            // FIX: session check
            if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
            notificationRepository.findById(id).ifPresent(n -> {
                n.setStatus(Notification.NotificationStatus.READ);
                n.setReadAt(LocalDateTime.now());
                notificationRepository.save(n);
            });
            return "redirect:/user/notifications";
        } catch (Exception e) {
            log.error("Error marking notification as read", e);
            return "redirect:/user/notifications?error=Failed+to+update+notification";
        }
    }

    @PostMapping("/user/notification/{id}/delete")
    public String deleteNotification(@PathVariable Long id, HttpSession session) {
        try {
            if (session.getAttribute("loggedInUser") == null) return "redirect:/login";
            notificationRepository.findById(id).ifPresent(n -> {
                n.setStatus(Notification.NotificationStatus.DELETED);
                notificationRepository.save(n);
            });
            return "redirect:/user/notifications";
        } catch (Exception e) {
            log.error("Error deleting notification", e);
            return "redirect:/user/notifications?error=Failed+to+delete+notification";
        }
    }

    @GetMapping("/api/user/notifications/unread-count")
    @ResponseBody
    public Long getUnreadCount(HttpSession session) {
        try {
            // FIX: use loggedInUser
            User user = (User) session.getAttribute("loggedInUser");
            if (user == null) return 0L;
            return notificationRepository.countByUserAndStatus(
                    user, Notification.NotificationStatus.UNREAD);
        } catch (Exception e) {
            log.error("Error fetching unread count", e);
            return 0L;
        }
    }

    // ════════════════════════ ADMIN NOTIFICATIONS ════════════════════════

    @GetMapping("/admin/notifications")
    public String getAdminNotifications(Model model, Pageable pageable, HttpSession session) {
        try {
            // FIX: was getAttribute("adminId") — auth stores "loggedInAdmin" (Admin object)
            Admin admin = (Admin) session.getAttribute("loggedInAdmin");
            if (admin == null) return "redirect:/admin/login";

            Page<Notification> notifications = notificationRepository
                    .findAllByAdminOrderByCreatedAtDesc(admin, pageable);
            Long unreadCount = notificationRepository.countByAdminAndStatus(
                    admin, Notification.NotificationStatus.UNREAD);

            model.addAttribute("notifications", notifications);
            model.addAttribute("unreadCount", unreadCount);
            model.addAttribute("totalNotifications",
                    notificationRepository.findAllByAdminOrderByCreatedAtDesc(admin, Pageable.unpaged()).getTotalElements());
            model.addAttribute("admin", admin);
            return "admin/notifications";
        } catch (Exception e) {
            log.error("Error loading admin notifications", e);
            return "redirect:/admin/dashboard?error=Failed+to+load+notifications";
        }
    }

    @PostMapping("/admin/notification/{id}/read")
    public String markAdminNotificationAsRead(@PathVariable Long id, HttpSession session) {
        try {
            // FIX: session check
            if (session.getAttribute("loggedInAdmin") == null) return "redirect:/admin/login";
            notificationRepository.findById(id).ifPresent(n -> {
                n.setStatus(Notification.NotificationStatus.READ);
                n.setReadAt(LocalDateTime.now());
                notificationRepository.save(n);
            });
            return "redirect:/admin/notifications";
        } catch (Exception e) {
            log.error("Error marking admin notification as read", e);
            return "redirect:/admin/notifications?error=Failed+to+update+notification";
        }
    }

    @PostMapping("/admin/notification/{id}/delete")
    public String deleteAdminNotification(@PathVariable Long id, HttpSession session) {
        try {
            if (session.getAttribute("loggedInAdmin") == null) return "redirect:/admin/login";
            notificationRepository.findById(id).ifPresent(n -> {
                n.setStatus(Notification.NotificationStatus.DELETED);
                notificationRepository.save(n);
            });
            return "redirect:/admin/notifications";
        } catch (Exception e) {
            log.error("Error deleting admin notification", e);
            return "redirect:/admin/notifications?error=Failed+to+delete+notification";
        }
    }

    @GetMapping("/api/admin/notifications/unread-count")
    @ResponseBody
    public Long getAdminUnreadCount(HttpSession session) {
        try {
            // FIX: use loggedInAdmin
            Admin admin = (Admin) session.getAttribute("loggedInAdmin");
            if (admin == null) return 0L;
            return notificationRepository.countByAdminAndStatus(
                    admin, Notification.NotificationStatus.UNREAD);
        } catch (Exception e) {
            log.error("Error fetching admin unread count", e);
            return 0L;
        }
    }

    // ════════════════════════ INTERNAL HELPERS ════════════════════════

    public void createNotification(User user, String title, String message,
                                   Notification.NotificationType type) {
        try {
            Notification notification = Notification.builder()
                    .user(user)
                    .title(title)
                    .message(message)
                    .type(type)
                    .status(Notification.NotificationStatus.UNREAD)
                    .recipientEmail(user.getEmail())
                    .createdAt(LocalDateTime.now())
                    .emailSent(false)
                    .build();
            notificationRepository.save(notification);

            emailService.sendEmail(user.getEmail(), title, message);
            notification.setEmailSent(true);
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.error("Error creating notification for user: {}", user.getUsername(), e);
        }
    }

    public void createAdminNotification(Admin admin, String title, String message,
                                        Notification.NotificationType type) {
        try {
            Notification notification = Notification.builder()
                    .admin(admin)
                    .title(title)
                    .message(message)
                    .type(type)
                    .status(Notification.NotificationStatus.UNREAD)
                    .recipientEmail(admin.getEmail())
                    .createdAt(LocalDateTime.now())
                    .emailSent(false)
                    .build();
            notificationRepository.save(notification);

            emailService.sendNotificationToAdmin(admin.getEmail(), title, message);
            notification.setEmailSent(true);
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.error("Error creating notification for admin: {}", admin.getUsername(), e);
        }
    }
}