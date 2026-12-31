package com.payroll.service;

import java.time.LocalDate;

import java.time.YearMonth;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import com.payroll.event.PayrollFileEvent;
import com.payroll.dto.ItemDecisionRequest;
import com.payroll.dto.VariableItemDto;
import com.payroll.dto.VariableItemRequest;
import com.payroll.entity.AppUser;
import com.payroll.entity.AuditLog;
import com.payroll.entity.Employee;
import com.payroll.entity.PayrollFile;
import com.payroll.entity.VariableItem;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.OverallStatus;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.AuditLogRepository;
import com.payroll.repository.PayrollFileRepository;
import com.payroll.repository.VariableItemRepository;

@Service
public class VariableItemService {

    private final VariableItemRepository items;
    private final PayrollFileRepository files;
    private final AppUserRepository users;
    private final AuditLogRepository audit;
    private final FileAccess access;

    public VariableItemService(VariableItemRepository items, PayrollFileRepository files,
                               AppUserRepository users, AuditLogRepository audit, FileAccess access) {
        this.items = items;
        this.files = files;
        this.users = users;
        this.audit = audit;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<VariableItemDto> findByFile(Integer payrollFileId, Integer userId) {
        PayrollFile file = files.findById(payrollFileId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable : " + payrollFileId));
        access.requireRead(userId, file);
        return items.findByPayrollFileId(payrollFileId).stream().map(VariableItemDto::from).toList();
    }

    @Transactional
    public VariableItemDto create(VariableItemRequest r) {
        PayrollFile file = files.findById(r.payrollFileId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dossier introuvable : " + r.payrollFileId()));
        checkEditable(file);
        checkDateInPeriod(file, r.date());

        VariableItem item = new VariableItem();
        item.setPayrollFile(file);
        item.setEmployee(file.getEmployee());
        apply(item, r);
        return VariableItemDto.from(items.save(item));
    }

    @Transactional
    public VariableItemDto update(Integer id, VariableItemRequest r) {
        VariableItem item = getOrThrow(id);
        PayrollFile file = item.getPayrollFile();
        if (!file.getId().equals(r.payrollFileId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un élément ne peut pas changer de dossier");
        }
        checkEditable(file);
        checkDateInPeriod(file, r.date());
        apply(item, r);
        return VariableItemDto.from(item);
    }

    @Transactional
    public void delete(Integer id) {
        VariableItem item = getOrThrow(id);
        checkEditable(item.getPayrollFile());
        items.delete(item);
    }

    // Le responsable approuve ou rejette un élément de SON département
    @Transactional
    public VariableItemDto decide(Integer id, ItemDecisionRequest r, Integer userId) {
        if (r.status() == ItemStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La décision doit être APPROVED ou REJECTED");
        }
        VariableItem item = getOrThrow(id);
        PayrollFile file = item.getPayrollFile();
        if (file.getOverallStatus() != OverallStatus.PENDING_MANAGER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier n'est pas en attente de validation du responsable (statut actuel : "
                    + file.getOverallStatus() + ")");
        }
        if (item.getStatus() != ItemStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet élément a déjà été traité");
        }

        AppUser manager = users.findById(userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
        Employee managerEmployee = manager.getEmployee();
        Integer itemDepartmentId = item.getEmployee().getDepartment().getId();
        if (managerEmployee == null
                || !managerEmployee.getDepartment().getId().equals(itemDepartmentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cet élément n'appartient pas à votre département");
        }

        item.setStatus(r.status());

        AuditLog log = new AuditLog();
        log.setUser(manager);
        log.setAction("ITEM_" + r.status());
        log.setTarget("variable_item:" + id);
        log.setDetails(r.comment());
        audit.save(log);

        return VariableItemDto.from(item);
    }

    private VariableItem getOrThrow(Integer id) {
        return items.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Élément introuvable : " + id));
    }

    private void apply(VariableItem item, VariableItemRequest r) {
        item.setType(r.type());
        item.setAmountOrDuration(r.amountOrDuration());
        item.setPeriod(r.date());
    }

    private void checkEditable(PayrollFile file) {
        if (file.getOverallStatus() != OverallStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Les éléments ne sont modifiables que si le dossier est en brouillon (statut actuel : "
                    + file.getOverallStatus() + ")");
        }
    }

    private void checkDateInPeriod(PayrollFile file, LocalDate date) {
        if (!YearMonth.from(date).equals(YearMonth.parse(file.getPeriod()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date doit appartenir à la période du dossier (" + file.getPeriod() + ")");
        }
    }
}