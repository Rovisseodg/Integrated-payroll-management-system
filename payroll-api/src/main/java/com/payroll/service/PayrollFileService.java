package com.payroll.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.dto.PayrollFileDto;
import com.payroll.dto.PayrollFileRequest;
import com.payroll.entity.AuditLog;
import com.payroll.entity.Employee;
import com.payroll.entity.PayrollFile;
import com.payroll.entity.VariableItem;
import com.payroll.enums.Decision;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.OverallStatus;
import com.payroll.enums.ValidationLevel;
import com.payroll.event.PayrollFileEvent;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.AuditLogRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.PayrollFileRepository;
import com.payroll.repository.ValidationRepository;
import com.payroll.repository.VariableItemRepository;
import com.payroll.entity.AppUser;

@Service
public class PayrollFileService {

    private final PayrollFileRepository files;
    private final EmployeeRepository employees;
    private final VariableItemRepository items;
    private final ValidationRepository validations;
    private final AppUserRepository users;
    private final AuditLogRepository audit;
    private final ApplicationEventPublisher events;
    private final FileAccess access;

    public PayrollFileService(PayrollFileRepository files, EmployeeRepository employees,
                              VariableItemRepository items, ValidationRepository validations,
                              AppUserRepository users, AuditLogRepository audit,
                              ApplicationEventPublisher events, FileAccess access) {
        this.files = files;
        this.employees = employees;
        this.items = items;
        this.validations = validations;
        this.users = users;
        this.audit = audit;
        this.events = events;
        this.access = access;
    }
    @Transactional(readOnly = true)
    public List<PayrollFileDto> search(String period, OverallStatus status, Integer userId) {
        AppUser user = access.userOf(userId);
        return files.findAllWithEmployee().stream()
                .filter(f -> access.canRead(user, f))
                .filter(f -> period == null || f.getPeriod().equals(period))
                .filter(f -> status == null || f.getOverallStatus() == status)
                .map(PayrollFileDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PayrollFileDto findById(Integer id, Integer userId) {
        PayrollFile file = getOrThrow(id);
        access.requireRead(userId, file);
        return PayrollFileDto.from(file);
    }

    @Transactional
    public PayrollFileDto create(PayrollFileRequest request) {
        Employee employee = employees.findById(request.employeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Employé introuvable : " + request.employeeId()));

        if (!employee.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Impossible de créer un dossier pour un employé inactif");
        }
        if (files.existsByEmployeeIdAndPeriod(employee.getId(), request.period())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un dossier existe déjà pour cet employé et la période " + request.period());
        }

        PayrollFile file = new PayrollFile();
        file.setEmployee(employee);
        file.setPeriod(request.period());
        return PayrollFileDto.from(files.save(file));
    }

    // RH soumet le dossier au responsable : DRAFT -> PENDING_MANAGER
    @Transactional
    public PayrollFileDto submit(Integer id, Integer userId) {
        PayrollFile file = getOrThrow(id);
        if (file.getOverallStatus() != OverallStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un dossier en brouillon peut être soumis (statut actuel : "
                    + file.getOverallStatus() + ")");
        }
        if (!items.existsByPayrollFileId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier ne contient aucun élément variable");
        }
        file.setOverallStatus(OverallStatus.PENDING_MANAGER);
        file.setSubmittedAt(LocalDateTime.now());
        logAction(userId, "FILE_SUBMITTED", id, null);
        events.publishEvent(new PayrollFileEvent(PayrollFileEvent.Type.SUBMITTED, id, userId));
        return PayrollFileDto.from(file);
    }

    // RH consolide : PENDING_MANAGER -> PENDING_ACCOUNTING
    @Transactional
    public PayrollFileDto consolidate(Integer id, Integer userId) {
        PayrollFile file = getOrThrow(id);
        if (file.getOverallStatus() != OverallStatus.PENDING_MANAGER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier n'est pas en attente de validation du responsable (statut actuel : "
                    + file.getOverallStatus() + ")");
        }

        // L'approbation du responsable doit être la plus récente ET postérieure à la dernière soumission
        validations.findFirstByPayrollFileIdAndLevelOrderByValidatedAtDescIdDesc(id, ValidationLevel.MANAGER)
                .filter(v -> v.getDecision() == Decision.APPROVED)
                .filter(v -> file.getSubmittedAt() != null && v.getValidatedAt().isAfter(file.getSubmittedAt()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Le responsable n'a pas encore validé ce dossier"));

        List<VariableItem> list = items.findByPayrollFileId(id);
        if (list.stream().anyMatch(i -> i.getStatus() != ItemStatus.APPROVED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tous les éléments doivent être approuvés pour consolider le dossier");
        }

        file.setOverallStatus(OverallStatus.PENDING_ACCOUNTING);
        logAction(userId, "FILE_CONSOLIDATED", id, null);
        events.publishEvent(new PayrollFileEvent(PayrollFileEvent.Type.CONSOLIDATED, id, userId));
        return PayrollFileDto.from(file);
    }

    // RH rouvre un dossier (anomalie, correction) : retour en brouillon, éléments à revalider
    @Transactional
    public PayrollFileDto reopen(Integer id, Integer userId) {
        PayrollFile file = getOrThrow(id);
        if (file.getOverallStatus() == OverallStatus.TRANSFERRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un dossier déjà transféré ne peut pas être rouvert");
        }
        if (file.getOverallStatus() == OverallStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le dossier est déjà en brouillon");
        }
        String previous = file.getOverallStatus().name();
        items.findByPayrollFileId(id).forEach(i -> i.setStatus(ItemStatus.PENDING));
        file.setOverallStatus(OverallStatus.DRAFT);
        file.setSubmittedAt(null);
        logAction(userId, "FILE_REOPENED", id, "depuis " + previous);
        return PayrollFileDto.from(file);
    }

    private PayrollFile getOrThrow(Integer id) {
        return files.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Dossier introuvable : " + id));
    }

    private void logAction(Integer userId, String action, Integer fileId, String details) {
        AuditLog log = new AuditLog();
        log.setUser(users.getReferenceById(userId));
        log.setAction(action);
        log.setTarget("payroll_file:" + fileId);
        log.setDetails(details);
        audit.save(log);
    }
}