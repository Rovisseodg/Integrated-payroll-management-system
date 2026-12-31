package com.payroll.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.security.AppUserDetails;
import com.payroll.service.NotificationService;

import jakarta.servlet.http.HttpServletResponse;

@ControllerAdvice(basePackages = "com.payroll.web")
public class WebAdvice {

    private final NotificationService notifications;

    public WebAdvice(NotificationService notifications) {
        this.notifications = notifications;
    }

    @ModelAttribute("me")
    public AppUserDetails me(@AuthenticationPrincipal AppUserDetails me) {
        return me;
    }

    @ModelAttribute("unread")
    public Integer unread(@AuthenticationPrincipal AppUserDetails me) {
        return me == null ? 0 : notifications.list(me.getId(), true).size();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public String handleStatus(ResponseStatusException ex, Model model, HttpServletResponse response) {
        response.setStatus(ex.getStatusCode().value());
        model.addAttribute("status", ex.getStatusCode().value());
        model.addAttribute("message", ex.getReason() != null ? ex.getReason() : "Une erreur est survenue");
        return "erreur";
    }
}