package com.payroll.web;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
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

import com.payroll.dto.AnomalyDto;
import com.payroll.dto.AnomalyRequest;
import com.payroll.enums.AnomalyStatus;
import com.payroll.enums.Role;
import com.payroll.security.AppUserDetails;
import com.payroll.service.AnomalyService;

import jakarta.validation.Validator;

@Controller
@RequestMapping("/anomalies")
public class AnomalyWebController {

    private final AnomalyService anomalies;
    private final Validator validator;

    public AnomalyWebController(AnomalyService anomalies, Validator validator) {
        this.anomalies = anomalies;
        this.validator = validator;
    }

    // RH voit toutes les anomalies ; un employé voit uniquement les siennes
    @GetMapping
    public String list(@RequestParam(required = false) AnomalyStatus status,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        boolean hr = me.getRole() == Role.HR;
        List<AnomalyDto> list = hr ? anomalies.list(status) : anomalies.listMine(me.getId());
        model.addAttribute("anomalies", list);
        model.addAttribute("status", status);
        model.addAttribute("statuses", AnomalyStatus.values());
        model.addAttribute("isHr", hr);
        return "anomalies";
    }

    // Signalement depuis la page d'un dossier
    @PostMapping
    public String report(@RequestParam Integer payrollFileId, @RequestParam String comment,
                         @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        try {
            AnomalyRequest request = new AnomalyRequest(payrollFileId, comment.trim());
            var violations = validator.validate(request);
            if (!violations.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, violations.stream()
                        .map(v -> v.getMessage()).sorted().collect(Collectors.joining(" ; ")));
            }
            anomalies.create(request, me.getId());
            flash.addFlashAttribute("ok", "Anomalie signalée : RH a été prévenu.");
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/dossiers/" + payrollFileId;
    }

    @PostMapping("/{id}/resolution")
    public String resolve(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me,
                          RedirectAttributes flash) {
        try {
            anomalies.resolve(id, me.getId());
            flash.addFlashAttribute("ok", "Anomalie marquée comme résolue.");
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/anomalies";
    }
}