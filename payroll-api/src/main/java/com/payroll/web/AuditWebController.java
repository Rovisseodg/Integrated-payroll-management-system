package com.payroll.web;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.payroll.dto.AuditLogDto;
import com.payroll.service.AuditService;

@Controller
@RequestMapping("/admin/audit")
public class AuditWebController {

    private final AuditService audit;

    public AuditWebController(AuditService audit) {
        this.audit = audit;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String target,
                       @RequestParam(required = false) String action, Model model) {
        List<AuditLogDto> all = audit.latest();
        String needle = (target == null || target.isBlank()) ? null : target.trim().toLowerCase();
        String actionFilter = (action == null || action.isBlank()) ? null : action;

        List<AuditLogDto> entries = all.stream()
                .filter(a -> needle == null || (a.target() != null && a.target().toLowerCase().contains(needle)))
                .filter(a -> actionFilter == null || a.action().equals(actionFilter))
                .toList();

        model.addAttribute("entries", entries);
        model.addAttribute("actions", all.stream().map(AuditLogDto::action).distinct().sorted().toList());
        model.addAttribute("target", target);
        model.addAttribute("action", actionFilter);
        return "admin-audit";
    }
}