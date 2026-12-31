package com.payroll.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

import com.payroll.dto.PasswordResetRequest;
import com.payroll.dto.UserCreateRequest;
import com.payroll.enums.Role;
import com.payroll.security.AppUserDetails;
import com.payroll.service.UserAdminService;

@Controller
@RequestMapping("/admin/utilisateurs")
public class UserWebController {

    private final UserAdminService users;
    private final RequestChecker checker;

    public UserWebController(UserAdminService users, RequestChecker checker) {
        this.users = users;
        this.checker = checker;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("accounts", users.list());
        model.addAttribute("freeEmployees", users.employeesWithoutAccount());
        model.addAttribute("roles", Role.values());
        return "admin-utilisateurs";
    }

    @PostMapping
    public String create(@ModelAttribute UserCreateRequest request,
                         @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        return act(flash, "Compte créé.", () -> {
            checker.check(request);
            users.create(request, me.getId());
        });
    }

    @PostMapping("/{id}/role")
    public String changeRole(@PathVariable Integer id, @RequestParam Role role,
                             @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        return act(flash, "Rôle modifié : il s'applique à la prochaine connexion de l'utilisateur.",
                () -> users.changeRole(id, role, me.getId()));
    }

    @PostMapping("/{id}/mot-de-passe")
    public String resetPassword(@PathVariable Integer id, @RequestParam String password,
                                @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        return act(flash, "Mot de passe réinitialisé.", () -> {
            checker.check(new PasswordResetRequest(password));
            users.resetPassword(id, password, me.getId());
        });
    }

    private String act(RedirectAttributes flash, String okMessage, Runnable action) {
        try {
            action.run();
            flash.addFlashAttribute("ok", okMessage);
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", e.getReason());
        }
        return "redirect:/admin/utilisateurs";
    }
}