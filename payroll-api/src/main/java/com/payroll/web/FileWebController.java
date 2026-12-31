package com.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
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

import com.payroll.dto.ItemDecisionRequest;
import com.payroll.dto.PayrollFileDto;
import com.payroll.dto.PayrollFileRequest;
import com.payroll.dto.ValidationRequest;
import com.payroll.dto.VariableItemDto;
import com.payroll.dto.VariableItemRequest;
import com.payroll.enums.Decision;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.ItemType;
import com.payroll.enums.OverallStatus;
import com.payroll.enums.Role;
import com.payroll.security.AppUserDetails;
import com.payroll.service.EmployeeService;
import com.payroll.service.PayrollFileService;
import com.payroll.service.TransferService;
import com.payroll.service.ValidationService;
import com.payroll.service.VariableItemService;

import jakarta.validation.Validator;

@Controller
@RequestMapping("/dossiers")
public class FileWebController {

    private final PayrollFileService files;
    private final VariableItemService items;
    private final ValidationService validations;
    private final TransferService transfers;
    private final EmployeeService employees;
    private final Validator validator;

    public FileWebController(PayrollFileService files, VariableItemService items,
                             ValidationService validations, TransferService transfers,
                             EmployeeService employees, Validator validator) {
        this.files = files;
        this.items = items;
        this.validations = validations;
        this.transfers = transfers;
        this.employees = employees;
        this.validator = validator;
    }

    // ------------------------------------------------------------------ consultation

    @GetMapping
    public String list(@RequestParam(required = false) String period,
                       @RequestParam(required = false) OverallStatus status,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        String periodFilter = (period == null || period.isBlank()) ? null : period;
        model.addAttribute("files", files.search(periodFilter, status, me.getId()));
        model.addAttribute("period", periodFilter);
        model.addAttribute("status", status);
        model.addAttribute("statuses", OverallStatus.values());
        return "dossiers";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        PayrollFileDto file = files.findById(id, me.getId());
        model.addAttribute("file", file);
        model.addAttribute("items", items.findByFile(id, me.getId()));
        model.addAttribute("history", validations.history(id, me.getId()));
        model.addAttribute("actions", FileActions.of(me.getRole(), file.status()));
        model.addAttribute("types", ItemType.values());
        return "dossier";
    }

    // ------------------------------------------------------------------ saisie (RH) : création d'un dossier

    @GetMapping("/nouveau")
    public String newForm(Model model) {
        model.addAttribute("employees", employees.findAll());
        return "dossier-nouveau";
    }

    @PostMapping
    public String create(@RequestParam Integer employeeId, @RequestParam String period,
                         RedirectAttributes flash) {
        try {
            PayrollFileRequest request = new PayrollFileRequest(employeeId, period);
            check(request);
            PayrollFileDto created = files.create(request);
            flash.addFlashAttribute("ok", "Dossier créé. Ajoutez les éléments variables, puis soumettez-le.");
            return "redirect:/dossiers/" + created.id();
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", messageOf(e));
            return "redirect:/dossiers/nouveau";
        }
    }

    // ------------------------------------------------------------------ saisie (RH) : éléments variables

    @PostMapping("/{id}/elements")
    public String addItem(@PathVariable Integer id, @RequestParam ItemType type,
                          @RequestParam BigDecimal amountOrDuration,
                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          RedirectAttributes flash) {
        return act(id, flash, "Élément ajouté.", () -> {
            VariableItemRequest request = new VariableItemRequest(id, type, amountOrDuration, date);
            check(request);
            items.create(request);
        });
    }

    @GetMapping("/{id}/elements/{itemId}/modifier")
    public String editForm(@PathVariable Integer id, @PathVariable Integer itemId,
                           @AuthenticationPrincipal AppUserDetails me, Model model) {
        PayrollFileDto file = files.findById(id, me.getId());
        VariableItemDto item = items.findByFile(id, me.getId()).stream()
                .filter(i -> i.id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Élément introuvable : " + itemId));
        model.addAttribute("file", file);
        model.addAttribute("item", item);
        model.addAttribute("types", ItemType.values());
        return "element-modifier";
    }

    @PostMapping("/{id}/elements/{itemId}/modifier")
    public String updateItem(@PathVariable Integer id, @PathVariable Integer itemId,
                             @RequestParam ItemType type, @RequestParam BigDecimal amountOrDuration,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             RedirectAttributes flash) {
        return act(id, flash, "Élément modifié.", () -> {
            VariableItemRequest request = new VariableItemRequest(id, type, amountOrDuration, date);
            check(request);
            items.update(itemId, request);
        });
    }

    @PostMapping("/{id}/elements/{itemId}/suppression")
    public String deleteItem(@PathVariable Integer id, @PathVariable Integer itemId, RedirectAttributes flash) {
        return act(id, flash, "Élément supprimé.", () -> items.delete(itemId));
    }

    // ------------------------------------------------------------------ actions de RH

    @PostMapping("/{id}/soumission")
    public String submit(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me,
                         RedirectAttributes flash) {
        return act(id, flash, "Dossier soumis au responsable.", () -> files.submit(id, me.getId()));
    }

    @PostMapping("/{id}/consolidation")
    public String consolidate(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me,
                              RedirectAttributes flash) {
        return act(id, flash, "Dossier consolidé et transmis à la comptabilité.",
                () -> files.consolidate(id, me.getId()));
    }

    @PostMapping("/{id}/reouverture")
    public String reopen(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me,
                         RedirectAttributes flash) {
        return act(id, flash, "Dossier rouvert : il est repassé en brouillon et ses éléments sont à revalider.",
                () -> files.reopen(id, me.getId()));
    }

    // ------------------------------------------------------------------ actions du responsable

    @PostMapping("/{id}/elements/{itemId}/statut")
    public String decideItem(@PathVariable Integer id, @PathVariable Integer itemId,
                             @RequestParam ItemStatus status,
                             @RequestParam(required = false) String comment,
                             @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        String message = status == ItemStatus.APPROVED ? "Élément approuvé." : "Élément rejeté.";
        return act(id, flash, message,
                () -> items.decide(itemId, new ItemDecisionRequest(status, blankToNull(comment)), me.getId()));
    }

    // ------------------------------------------------------------------ validation (responsable ou comptabilité)

    @PostMapping("/{id}/validation")
    public String validate(@PathVariable Integer id, @RequestParam Decision decision,
                           @RequestParam(required = false) String comment,
                           @AuthenticationPrincipal AppUserDetails me, RedirectAttributes flash) {
        ValidationRequest request = new ValidationRequest(decision, blankToNull(comment));
        try {
            if (me.getRole() == Role.ACCOUNTING) {
                validations.accountingDecision(id, request, me.getId());
                if (decision == Decision.APPROVED) {
                    reportTransfer(transfers.transfer(id, me.getId()), flash, "Validation enregistrée. ");
                } else {
                    flash.addFlashAttribute("ok", "Dossier rejeté. RH peut le rouvrir pour correction.");
                }
            } else {
                validations.managerDecision(id, request, me.getId());
                flash.addFlashAttribute("ok", decision == Decision.APPROVED
                        ? "Dossier validé. RH peut maintenant le consolider."
                        : "Dossier rejeté. RH peut le rouvrir pour correction.");
            }
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", messageOf(e));
        }
        return "redirect:/dossiers/" + id;
    }

    // ------------------------------------------------------------------ relance du transfert (comptabilité)

    @PostMapping("/{id}/transfert")
    public String retryTransfer(@PathVariable Integer id, @AuthenticationPrincipal AppUserDetails me,
                                RedirectAttributes flash) {
        try {
            reportTransfer(transfers.transfer(id, me.getId()), flash, "");
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", messageOf(e));
        }
        return "redirect:/dossiers/" + id;
    }

    // ------------------------------------------------------------------ outils

    // Exécute une action, mémorise un message de réussite ou d'erreur, puis revient sur le dossier
    private String act(Integer fileId, RedirectAttributes flash, String okMessage, Runnable action) {
        try {
            action.run();
            flash.addFlashAttribute("ok", okMessage);
        } catch (ResponseStatusException e) {
            flash.addFlashAttribute("error", messageOf(e));
        }
        return "redirect:/dossiers/" + fileId;
    }

    // Applique les règles de validation des DTO (les mêmes que pour l'API)
    private void check(Object request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String message = violations.stream().map(v -> v.getMessage()).sorted()
                    .collect(Collectors.joining(" ; "));
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private void reportTransfer(PayrollFileDto result, RedirectAttributes flash, String prefix) {
        if (result.status() == OverallStatus.TRANSFERRED) {
            flash.addFlashAttribute("ok", prefix + "Dossier transféré au système de paie (référence "
                    + result.externalReference() + ").");
        } else {
            flash.addFlashAttribute("error", prefix
                    + "Le transfert a échoué : le dossier reste à relancer par la comptabilité.");
        }
    }

    private static String messageOf(ResponseStatusException e) {
        return e.getReason() != null ? e.getReason() : "Action refusée";
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}