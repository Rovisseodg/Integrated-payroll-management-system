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

import com.payroll.dto.PayrollFileDto;
import com.payroll.dto.PayrollFileRequest;
import com.payroll.dto.ValidationRequest;
import com.payroll.enums.Decision;
import com.payroll.enums.OverallStatus;
import com.payroll.security.CurrentUser;
import com.payroll.service.PayrollFileService;
import com.payroll.service.TransferService;
import com.payroll.service.ValidationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/dossiers-paie")
public class PayrollFileController {

    private final PayrollFileService service;
    private final ValidationService validationService;
    private final TransferService transferService;

    public PayrollFileController(PayrollFileService service, ValidationService validationService,
                                 TransferService transferService) {
        this.service = service;
        this.validationService = validationService;
        this.transferService = transferService;
    }

    @GetMapping
    public List<PayrollFileDto> list(@RequestParam(required = false) String period,
                                     @RequestParam(required = false) OverallStatus status,
                                     @AuthenticationPrincipal Jwt jwt) {
        return service.search(period, status, CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    public PayrollFileDto get(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.findById(id, CurrentUser.id(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PayrollFileDto create(@Valid @RequestBody PayrollFileRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/soumission")
    public PayrollFileDto submit(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(id, CurrentUser.id(jwt));
    }

    @PatchMapping("/{id}/validation")
    public PayrollFileDto validate(@PathVariable Integer id,
                                   @Valid @RequestBody ValidationRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        Integer userId = CurrentUser.id(jwt);
        if ("ACCOUNTING".equals(jwt.getClaimAsString("role"))) {
            PayrollFileDto validated = validationService.accountingDecision(id, request, userId);
            if (request.decision() == Decision.APPROVED) {
                // Validation enregistrée : le transfert part tout de suite, hors transaction
                return transferService.transfer(id, userId);
            }
            return validated;
        }
        return validationService.managerDecision(id, request, userId);
    }

    @PostMapping("/{id}/consolidation")
    public PayrollFileDto consolidate(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.consolidate(id, CurrentUser.id(jwt));
    }

    @PatchMapping("/{id}/reouverture")
    public PayrollFileDto reopen(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.reopen(id, CurrentUser.id(jwt));
    }

    // Relance manuelle d'un transfert en échec
    @PostMapping("/{id}/transfert")
    public PayrollFileDto transfer(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return transferService.transfer(id, CurrentUser.id(jwt));
    }
}