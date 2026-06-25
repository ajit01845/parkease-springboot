package com.parkease.parkease.controller;

import com.parkease.parkease.model.Admin;
import com.parkease.parkease.model.ContactMessage;
import com.parkease.parkease.repository.ContactMessageRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.mail.internet.MimeMessage;
import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminContactController {

    @Autowired
    private ContactMessageRepository contactRepo;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    private static final String ADMIN_EMAIL = "parkeasemycar@gmail.com";

    // ── GET /admin/contact-messages ───────────────────────────────
    @GetMapping("/contact-messages")
    public String allMessages(HttpSession session, Model model,
                              @RequestParam(required = false) String status) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        if (admin == null) return "redirect:/admin/login";

        List<ContactMessage> messages;
        if (status != null && !status.isBlank()) {
            messages = contactRepo.findByStatusOrderByCreatedAtDesc(status);
        } else {
            messages = contactRepo.findAllByOrderByCreatedAtDesc();
        }

        model.addAttribute("admin", admin);
        model.addAttribute("messages", messages);
        model.addAttribute("filterStatus", status);
        model.addAttribute("openCount",       contactRepo.countByStatus("OPEN"));
        model.addAttribute("inProgressCount", contactRepo.countByStatus("IN_PROGRESS"));
        model.addAttribute("resolvedCount",   contactRepo.countByStatus("RESOLVED"));
        model.addAttribute("urgentCount",     contactRepo.countByPriority("urgent"));
        return "admin/contact-messages";
    }

    // ── GET /admin/contact-messages/{id} ─────────────────────────
    @GetMapping("/contact-messages/{id}")
    public String viewMessage(@PathVariable Long id, HttpSession session, Model model) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        if (admin == null) return "redirect:/admin/login";

        ContactMessage msg = contactRepo.findById(id).orElse(null);
        if (msg == null) return "redirect:/admin/contact-messages";

        model.addAttribute("admin", admin);
        model.addAttribute("msg", msg);
        return "admin/contact-message-detail";
    }

    // ── POST /admin/contact-messages/{id}/reply ───────────────────
    @PostMapping("/contact-messages/{id}/reply")
    public String replyToMessage(@PathVariable Long id,
                                 @RequestParam String adminReply,
                                 @RequestParam(required = false, defaultValue = "RESOLVED") String newStatus,
                                 HttpSession session,
                                 RedirectAttributes ra) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        if (admin == null) return "redirect:/admin/login";

        ContactMessage msg = contactRepo.findById(id).orElse(null);
        if (msg == null) return "redirect:/admin/contact-messages";

        // Update message
        msg.setAdminReply(adminReply);
        msg.setStatus(newStatus);
        msg.setRepliedAt(LocalDateTime.now());
        contactRepo.save(msg);

        // Send reply email to user
        if (mailSender != null && msg.getEmail() != null) {
            try {
                MimeMessage mimeMsg = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMsg, false, "UTF-8");
                helper.setFrom(ADMIN_EMAIL);
                helper.setTo(msg.getEmail());
                helper.setSubject("Re: [ParkEase Support #" + id + "] " + msg.getSubject());
                helper.setText(
                    "Dear " + msg.getName() + ",\n\n" +
                    "Thank you for contacting ParkEase Support.\n\n" +
                    "Your ticket #" + id + " has been " + newStatus.toLowerCase() + ".\n\n" +
                    "━━━ Our Reply ━━━\n\n" +
                    adminReply + "\n\n" +
                    "━━━━━━━━━━━━━━━\n\n" +
                    "If you have further questions, please reply to this email or:\n" +
                    "📞 Call: +91 93598 45632\n" +
                    "💬 WhatsApp: https://wa.me/919359845632\n\n" +
                    "Best regards,\nParkEase Support Team\nparkeasemycar@gmail.com", false);
                mailSender.send(mimeMsg);
                ra.addFlashAttribute("success", "✅ Reply sent to " + msg.getEmail());
            } catch (Exception e) {
                ra.addFlashAttribute("warning", "⚠️ Reply saved but email failed: " + e.getMessage());
            }
        } else {
            ra.addFlashAttribute("success", "✅ Reply saved (email not configured).");
        }

        return "redirect:/admin/contact-messages/" + id;
    }

    // ── POST /admin/contact-messages/{id}/status ──────────────────
    @PostMapping("/contact-messages/{id}/status")
    public String updateStatus(@PathVariable Long id,
                               @RequestParam String status,
                               HttpSession session, RedirectAttributes ra) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        if (admin == null) return "redirect:/admin/login";

        contactRepo.findById(id).ifPresent(msg -> {
            msg.setStatus(status);
            contactRepo.save(msg);
        });
        ra.addFlashAttribute("success", "Status updated to " + status);
        return "redirect:/admin/contact-messages";
    }

    // ── DELETE /admin/contact-messages/{id} ───────────────────────
    @PostMapping("/contact-messages/{id}/delete")
    public String deleteMessage(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        Admin admin = (Admin) session.getAttribute("loggedInAdmin");
        if (admin == null) return "redirect:/admin/login";

        contactRepo.deleteById(id);
        ra.addFlashAttribute("success", "Message #" + id + " deleted.");
        return "redirect:/admin/contact-messages";
    }
}