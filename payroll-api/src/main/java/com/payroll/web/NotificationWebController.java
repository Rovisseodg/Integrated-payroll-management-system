package com.payroll.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.payroll.security.AppUserDetails;
import com.payroll.service.NotificationService;

@Controller
@RequestMapping("/notifications")
public class NotificationWebController {

    private final NotificationService notifications;

    public NotificationWebController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("notifications", notifications.list(me.getId(), unreadOnly));
        model.addAttribute("unreadOnly", unreadOnly);
        return "notifications";
    }

    @PostMapping("/{id}/lecture")
    public String markRead(@PathVariable Integer id,
                           @RequestParam(defaultValue = "false") boolean unreadOnly,
                           @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        try {
            notifications.markRead(id, me.getId());
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/notifications" + (unreadOnly ? "?unreadOnly=true" : "");
    }

    @PostMapping("/lecture-toutes")
    public String markAllRead(@AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        int count = notifications.markAllRead(me.getId());
        flash.addFlashAttribute("ok", count + " notification(s) marquée(s) comme lue(s).");
        return "redirect:/notifications";
    }
}