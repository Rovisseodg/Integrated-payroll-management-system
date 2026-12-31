package com.payroll.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.payroll.dto.EmployeeRequest;
import com.payroll.service.DepartmentService;
import com.payroll.service.EmployeeService;

@Controller
@RequestMapping("/employes")
public class EmployeeWebController {

    private final EmployeeService employees;
    private final DepartmentService departments;
    private final RequestChecker checker;

    public EmployeeWebController(EmployeeService employees, DepartmentService departments,
                                 RequestChecker checker) {
        this.employees = employees;
        this.departments = departments;
        this.checker = checker;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "all") String active, Model model) {
        Boolean filter = switch (active) {
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            default -> null;
        };
        model.addAttribute("employees", employees.search(q, filter));
        model.addAttribute("q", q);
        model.addAttribute("active", active);
        return "employes";
    }

    @GetMapping("/nouveau")
    public String newForm(Model model) {
        model.addAttribute("departments", departments.findAll());
        return "employe-form";
    }

    @PostMapping
    public String create(@ModelAttribute EmployeeRequest request, Model model, RedirectAttributes flash) {
        try {
            checker.check(request);
            employees.create(request);
            flash.addFlashAttribute("ok", "Employé créé.");
            return "redirect:/employes";
        } catch (ResponseStatusException e) {
            // On réaffiche le formulaire avec ce qui a été saisi
            model.addAttribute("form", request);
            model.addAttribute("departments", departments.findAll());
            model.addAttribute("error", e.getReason());
            return "employe-form";
        }
    }

    @GetMapping("/{id}/modifier")
    public String editForm(@PathVariable Integer id, Model model) {
        model.addAttribute("form", employees.toRequest(id));
        model.addAttribute("editId", id);
        model.addAttribute("departments", departments.findAll());
        return "employe-form";
    }

    @PostMapping("/{id}/modifier")
    public String update(@PathVariable Integer id, @ModelAttribute EmployeeRequest request, Model model,
                         RedirectAttributes flash) {
        try {
            checker.check(request);
            employees.update(id, request);
            flash.addFlashAttribute("ok", "Employé modifié.");
            return "redirect:/employes";
        } catch (ResponseStatusException e) {
            model.addAttribute("form", request);
            model.addAttribute("editId", id);
            model.addAttribute("departments", departments.findAll());
            model.addAttribute("error", e.getReason());
            return "employe-form";
        }
    }

    @PostMapping("/{id}/desactivation")
    public String deactivate(@PathVariable Integer id, RedirectAttributes flash) {
        return toggle(id, false, "Employé désactivé : il ne peut plus se connecter.", flash);
    }

    @PostMapping("/{id}/activation")
    public String activate(@PathVariable Integer id, RedirectAttributes flash) {
        return toggle(id, true, "Employé réactivé.", flash);
    }

    private String toggle(Integer id, boolean active, String okMessage, RedirectAttributes flash) {
        try {
            if (active) {
                employees.activate(id);
            } else {
                employees.deactivate(id);
            }
            flash.addFlashAttribute("ok", okMessage);
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/employes";
    }
}