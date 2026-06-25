package com.parkease.parkease.controller;

import com.parkease.parkease.model.ContactMessage;
import com.parkease.parkease.model.User;
import com.parkease.parkease.repository.ContactMessageRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.mail.internet.MimeMessage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Controller
@RequestMapping("/user")
public class ContactController {

    @Autowired
    private ContactMessageRepository contactRepo;

    // ── JavaMailSender is auto-configured by Spring Boot Mail ─────
    // If mail is not configured yet, use @Autowired(required=false)
    @Autowired(required = false)
    private JavaMailSender mailSender;

    private static final String ADMIN_EMAIL   = "parkeasemycar@gmail.com";
    private static final String UPLOAD_DIR    = "uploads/contact/";

    // ── GET /user/contact ─────────────────────────────────────────
    @GetMapping("/contact")
    public String contactPage(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";
        model.addAttribute("user", user);
        return "contact";
    }

    // ── POST /user/contact ────────────────────────────────────────
    @PostMapping("/contact")
    public String submitContact(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String bookingId,
            @RequestParam(required = false) String category,
            @RequestParam String subject,
            @RequestParam String message,
            @RequestParam(required = false, defaultValue = "normal") String priority,
            @RequestParam(value = "attachment", required = false) MultipartFile attachment,
            HttpSession session,
            RedirectAttributes ra) {

        User user = (User) session.getAttribute("loggedInUser");
        if (user == null) return "redirect:/login";

        // ── 1. Handle image upload ────────────────────────────────
        String attachmentPath = null;
        if (attachment != null && !attachment.isEmpty()) {
            try {
                File dir = new File(UPLOAD_DIR);
                if (!dir.exists()) dir.mkdirs();
                String filename = UUID.randomUUID() + "_" + attachment.getOriginalFilename();
                Path path = Paths.get(UPLOAD_DIR + filename);
                Files.write(path, attachment.getBytes());
                attachmentPath = path.toString();
            } catch (Exception e) {
                System.err.println("Failed to save attachment: " + e.getMessage());
            }
        }

        // ── 2. Save to database ───────────────────────────────────
        ContactMessage msg = new ContactMessage();
        msg.setUser(user);
        msg.setName(name);
        msg.setEmail(email);
        msg.setPhone(phone);
        msg.setBookingId(bookingId);
        msg.setCategory(category != null ? category : "General");
        msg.setSubject(subject);
        msg.setMessage(message);
        msg.setPriority(priority);
        msg.setAttachmentPath(attachmentPath);
        msg.setStatus("OPEN");
        ContactMessage saved = contactRepo.save(msg);

        // ── 3. Send email to admin ────────────────────────────────
        if (mailSender != null) {
            try {
                MimeMessage mimeMsg = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMsg, true, "UTF-8");

                helper.setFrom(ADMIN_EMAIL);
                helper.setTo(ADMIN_EMAIL);
                helper.setReplyTo(email);  // Reply goes back to user
                helper.setSubject("[ParkEase Support #" + saved.getId() + "] " + subject +
                                  " [" + priority.toUpperCase() + "]");

                // ── Email body (HTML) ─────────────────────────────
                String html = buildEmailHTML(saved);
                helper.setText(html, true);

                // ── Attach uploaded file if present ───────────────
                if (attachmentPath != null) {
                    File file = new File(attachmentPath);
                    if (file.exists()) {
                        helper.addAttachment(file.getName(), file);
                    }
                }

                mailSender.send(mimeMsg);
                System.out.println("✅ Contact email sent to " + ADMIN_EMAIL);

            } catch (Exception e) {
                // Don't block user if email fails — still show success
                System.err.println("❌ Email send failed: " + e.getMessage());
            }

            // ── Also send confirmation to user ────────────────────
            try {
                MimeMessage confirm = mailSender.createMimeMessage();
                MimeMessageHelper h2 = new MimeMessageHelper(confirm, false, "UTF-8");
                h2.setFrom(ADMIN_EMAIL);
                h2.setTo(email);
                h2.setSubject("✅ ParkEase — We received your message #" + saved.getId());
                h2.setText(
                    "Dear " + name + ",\n\n" +
                    "Thank you for contacting ParkEase Support!\n\n" +
                    "Ticket ID: #" + saved.getId() + "\n" +
                    "Subject: " + subject + "\n" +
                    "Priority: " + priority + "\n\n" +
                    "We will reply within:\n" +
                    "• Normal: 2 hours\n" +
                    "• High: 30 minutes\n" +
                    "• Urgent: Immediately\n\n" +
                    "You can also reach us at:\n" +
                    "📞 +91 93598 45632\n" +
                    "💬 WhatsApp: https://wa.me/919359845632\n\n" +
                    "Best regards,\nParkEase Support Team\n" +
                    "parkeasemycar@gmail.com", false);
                mailSender.send(confirm);
            } catch (Exception e) {
                System.err.println("❌ Confirmation email failed: " + e.getMessage());
            }
        } else {
            // Mail not configured — just log
            System.out.println("=== CONTACT FORM (mail not configured) ===");
            System.out.println("From: " + name + " <" + email + ">");
            System.out.println("Subject: " + subject);
            System.out.println("Message: " + message);
            System.out.println("DB saved with ID: " + saved.getId());
        }

        ra.addFlashAttribute("msgSuccess",
            "✅ Message sent! Ticket #" + saved.getId() +
            " created. We'll reply to " + email + " within 2 hours.");
        return "redirect:/user/contact";
    }

    // ── Build beautiful HTML email ────────────────────────────────
    private String buildEmailHTML(ContactMessage msg) {
        String priorityColor = switch (msg.getPriority().toLowerCase()) {
            case "urgent" -> "#E11D48";
            case "high"   -> "#D97706";
            default       -> "#16A34A";
        };

        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/></head>
            <body style="font-family:Arial,sans-serif;background:#F8FAFC;padding:20px;">
              <div style="max-width:600px;margin:0 auto;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 4px 20px rgba(0,0,0,.1);">
                <!-- Header -->
                <div style="background:linear-gradient(135deg,#4F46E5,#0D9488);padding:28px 32px;">
                  <h1 style="color:#fff;font-size:1.3rem;margin:0;">🅿 ParkEase Support Ticket</h1>
                  <p style="color:rgba(255,255,255,.7);margin:6px 0 0;font-size:.85rem;">
                    Ticket #%d · Priority:
                    <strong style="background:%s;color:#fff;padding:2px 10px;border-radius:20px;font-size:.8rem;">%s</strong>
                  </p>
                </div>
                <!-- Body -->
                <div style="padding:28px 32px;">
                  <table style="width:100%;border-collapse:collapse;">
                    <tr><td style="padding:8px 0;font-size:.85rem;color:#64748B;width:130px;">👤 From</td>
                        <td style="padding:8px 0;font-weight:700;color:#0F172A;font-size:.85rem;">%s</td></tr>
                    <tr style="border-top:1px dashed #E2E8F0;">
                        <td style="padding:8px 0;font-size:.85rem;color:#64748B;">📧 Email</td>
                        <td style="padding:8px 0;font-weight:700;color:#4F46E5;font-size:.85rem;"><a href="mailto:%s">%s</a></td></tr>
                    <tr style="border-top:1px dashed #E2E8F0;">
                        <td style="padding:8px 0;font-size:.85rem;color:#64748B;">📞 Phone</td>
                        <td style="padding:8px 0;font-size:.85rem;color:#0F172A;">%s</td></tr>
                    <tr style="border-top:1px dashed #E2E8F0;">
                        <td style="padding:8px 0;font-size:.85rem;color:#64748B;">🏷️ Category</td>
                        <td style="padding:8px 0;font-size:.85rem;color:#0F172A;">%s</td></tr>
                    <tr style="border-top:1px dashed #E2E8F0;">
                        <td style="padding:8px 0;font-size:.85rem;color:#64748B;">📋 Booking ID</td>
                        <td style="padding:8px 0;font-size:.85rem;color:#0F172A;font-family:monospace;">%s</td></tr>
                  </table>
                  
                  <div style="margin-top:20px;">
                    <div style="font-size:.82rem;font-weight:700;color:#64748B;text-transform:uppercase;letter-spacing:.08em;margin-bottom:8px;">📩 Subject</div>
                    <div style="background:#EEF2FF;border-left:4px solid #4F46E5;padding:12px 16px;border-radius:0 8px 8px 0;font-size:.9rem;font-weight:600;color:#3730A3;">%s</div>
                  </div>
                  
                  <div style="margin-top:20px;">
                    <div style="font-size:.82rem;font-weight:700;color:#64748B;text-transform:uppercase;letter-spacing:.08em;margin-bottom:8px;">💬 Message</div>
                    <div style="background:#F8FAFC;border:1px solid #E2E8F0;padding:16px;border-radius:9px;font-size:.87rem;color:#334155;line-height:1.7;white-space:pre-wrap;">%s</div>
                  </div>
                </div>
                <!-- Footer -->
                <div style="background:#F8FAFC;padding:16px 32px;border-top:1px solid #E2E8F0;font-size:.75rem;color:#94A3B8;">
                  <strong>ParkEase</strong> · Received at %s · Ticket #%d
                  <br/>Reply to this email to respond to the user directly.
                </div>
              </div>
            </body>
            </html>
            """.formatted(
            msg.getId(), priorityColor, msg.getPriority().toUpperCase(),
            msg.getName(),
            msg.getEmail(), msg.getEmail(),
            msg.getPhone()     != null ? msg.getPhone()     : "Not provided",
            msg.getCategory()  != null ? msg.getCategory()  : "General",
            msg.getBookingId() != null ? msg.getBookingId() : "N/A",
            msg.getSubject(),
            msg.getMessage(),
            msg.getCreatedAt().toString().replace("T", " ").substring(0, 16),
            msg.getId()
        );
    }
}