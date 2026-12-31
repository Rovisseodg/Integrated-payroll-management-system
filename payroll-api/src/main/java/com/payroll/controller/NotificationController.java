package com.payroll.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.payroll.dto.NotificationDto;
import com.payroll.security.CurrentUser;
import com.payroll.service.NotificationService;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<NotificationDto> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                      @AuthenticationPrincipal Jwt jwt) {
        return service.list(CurrentUser.id(jwt), unreadOnly);
    }

    @PatchMapping("/{id}/lecture")
    public NotificationDto markRead(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.markRead(id, CurrentUser.id(jwt));
    }
}