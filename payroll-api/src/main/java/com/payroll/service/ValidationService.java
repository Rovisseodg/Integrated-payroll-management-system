package com.payroll.service;

import java.util.List;


import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import com.payroll.event.PayrollFileEvent;
import com.payroll.dto.PayrollFileDto;
import com.payroll.dto.ValidationDto;
import com.payroll.dto.ValidationRequest;
import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.entity.PayrollFile;
import com.payroll.entity.Validation;
import com.payroll.entity.VariableItem;
import com.payroll.enums.Decision;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.OverallStatus;
import com.payroll.enums.ValidationLevel;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.PayrollFileRepository;
import com.payroll.repository.ValidationRepository;
import com.payroll.repository.VariableItemRepository;

@Service
public class ValidationService {

    private final PayrollFileRepository files;
    private final VariableItemRepository items;
    private final ValidationRepository validations;
    private final AppUserRepository users;
    private final ApplicationEventPublisher events;
    
    private final FileAccess access;

    public ValidationService(PayrollFileRepository files, VariableItemRepository items,
                             ValidationRepository validations, AppUserRepository users,
                             ApplicationEventPublisher events, FileAccess access) {
        this.files = files;
        this.items = items;
        this.validations = validations;
        this.users = users;
        this.events = events;
        this.access = access;
    }
    
    // Historique des décisions d'un dossier (visible par ceux qui ont le droit de lire le dossier)
    @Transactional(readOnly = true)
    public List<ValidationDto> history(Integer fileId, Integer userId) {
        PayrollFile file = getFile(fileId);
        access.requireRead(userId, file);
        return validations.findByPayrollFileIdOrderByValidatedAtAsc(fileId).stream()
                .map(ValidationDto::from).toList();
    }

    // Niveau 1 : le responsable du département
    @Transactional
    public PayrollFileDto managerDecision(Integer fileId, ValidationRequest r, Integer userId) {
        PayrollFile file = getFile(fileId);
        requireStatus(file, OverallStatus.PENDING_MANAGER, "validation du responsable");

        AppUser manager = getUser(userId);
        Employee me = manager.getEmployee();
        if (me == null || !me.getDepartment().getId()
                .equals(file.getEmployee().getDepartment().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Ce dossier n'appartient pas à votre département");
        }

        List<VariableItem> list = items.findByPayrollFileId(fileId);
        if (list.stream().anyMatch(i -> i.getStatus() == ItemStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tous les éléments doivent être traités avant de valider le dossier");
        }
        boolean anyRejected = list.stream().anyMatch(i -> i.getStatus() == ItemStatus.REJECTED);
        if (r.decision() == Decision.APPROVED && anyRejected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier contient des éléments rejetés : il doit être rejeté");
        }
        requireReasonIfRejected(r);

        record(file, manager, ValidationLevel.MANAGER, r);
        if (r.decision() == Decision.REJECTED) {
            file.setOverallStatus(OverallStatus.REJECTED);
            events.publishEvent(new PayrollFileEvent(PayrollFileEvent.Type.REJECTED, fileId, userId));
        } else {
            events.publishEvent(new PayrollFileEvent(PayrollFileEvent.Type.MANAGER_APPROVED, fileId, userId));
        }
        return PayrollFileDto.from(file);
    }

    // Niveau 2 : la comptabilité (PENDING_ACCOUNTING -> VALIDATED ou REJECTED)
    @Transactional
    public PayrollFileDto accountingDecision(Integer fileId, ValidationRequest r, Integer userId) {
        PayrollFile file = getFile(fileId);
        requireStatus(file, OverallStatus.PENDING_ACCOUNTING, "validation de la comptabilité");

        AppUser accountant = getUser(userId);
        requireReasonIfRejected(r);

        record(file, accountant, ValidationLevel.ACCOUNTING, r);
        file.setOverallStatus(r.decision() == Decision.APPROVED
                ? OverallStatus.VALIDATED : OverallStatus.REJECTED);
        if (r.decision() == Decision.REJECTED) {
            events.publishEvent(new PayrollFileEvent(PayrollFileEvent.Type.REJECTED, fileId, userId));
        }
        return PayrollFileDto.from(file);
    }

    private PayrollFile getFile(Integer id) {
        return files.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable : " + id));
    }

    private AppUser getUser(Integer id) {
        return users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
    }

    private void requireStatus(PayrollFile file, OverallStatus expected, String step) {
        if (file.getOverallStatus() != expected) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier n'est pas en attente de " + step + " (statut actuel : "
                    + file.getOverallStatus() + ")");
        }
    }

    private void requireReasonIfRejected(ValidationRequest r) {
        if (r.decision() == Decision.REJECTED
                && (r.comment() == null || r.comment().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un motif est obligatoire pour rejeter un dossier");
        }
    }

    private void record(PayrollFile file, AppUser user, ValidationLevel level, ValidationRequest r) {
        Validation validation = new Validation();
        validation.setPayrollFile(file);
        validation.setUser(user);
        validation.setLevel(level);
        validation.setDecision(r.decision());
        validation.setComment(r.comment());
        validations.save(validation);
    }
}