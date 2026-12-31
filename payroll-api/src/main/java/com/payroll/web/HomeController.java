package com.payroll.web;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.payroll.dto.PayrollFileDto;
import com.payroll.enums.OverallStatus;
import com.payroll.security.AppUserDetails;
import com.payroll.service.PayrollFileService;

@Controller
public class HomeController {

    private final PayrollFileService files;

    public HomeController(PayrollFileService files) {
        this.files = files;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal AppUserDetails me, Model model) {
        List<PayrollFileDto> visible = files.search(null, null, me.getId());
        Map<OverallStatus, Long> counts = visible.stream().collect(Collectors.groupingBy(
                PayrollFileDto::status, () -> new EnumMap<>(OverallStatus.class), Collectors.counting()));
        model.addAttribute("counts", counts);
        model.addAttribute("total", visible.size());
        model.addAttribute("statuses", OverallStatus.values());
        return "dashboard";
    }
}