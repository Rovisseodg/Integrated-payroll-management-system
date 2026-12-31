package com.payroll.controller;

import java.util.List;


import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.payroll.dto.AnomalyDto;
import com.payroll.dto.AnomalyRequest;
import com.payroll.enums.AnomalyStatus;
import com.payroll.security.CurrentUser;
import com.payroll.service.AnomalyService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/anomalies")
public class AnomalyController {

    private final AnomalyService service;

    public AnomalyController(AnomalyService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnomalyDto create(@Valid @RequestBody AnomalyRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, CurrentUser.id(jwt));
    }

    @GetMapping
    public List<AnomalyDto> list(@RequestParam(required = false) AnomalyStatus status) {
        return service.list(status);
    }

    @PatchMapping("/{id}/resolution")
    public AnomalyDto resolve(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.resolve(id, CurrentUser.id(jwt));
    }
}