package com.payroll.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.payroll.dto.DepartmentRequest;
import com.payroll.service.DepartmentService;

@Controller
@RequestMapping("/admin/departements")
public class DepartmentWebController {

    private final DepartmentService departments;
    private final RequestChecker checker;

    public DepartmentWebController(DepartmentService departments, RequestChecker checker) {
        this.departments = departments;
        this.checker = checker;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("departments", departments.summaries());
        return "admin-departements";
    }

    @PostMapping
    public String create(@RequestParam String name, RedirectAttributes flash) {
        return act(flash, "Département créé.", () -> {
            DepartmentRequest request = new DepartmentRequest(name);
            checker.check(request);
            departments.create(request);
        });
    }

    @PostMapping("/{id}/renommer")
    public String rename(@PathVariable Integer id, @RequestParam String name, RedirectAttributes flash) {
        return act(flash, "Département renommé.", () -> {
            DepartmentRequest request = new DepartmentRequest(name);
            checker.check(request);
            departments.rename(id, request);
        });
    }

    @PostMapping("/{id}/suppression")
    public String delete(@PathVariable Integer id, RedirectAttributes flash) {
        return act(flash, "Département supprimé.", () -> departments.delete(id));
    }

    private String act(RedirectAttributes flash, String okMessage, Runnable action) {
        try {
            action.run();
            flash.addFlashAttribute("ok", okMessage);
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/admin/departements";
    }
}