package com.payroll.service;

import java.math.BigDecimal;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import com.payroll.event.PayrollFileEvent;
import com.payroll.dto.PayrollFileDto;
import com.payroll.entity.AuditLog;
import com.payroll.entity.Employee;
import com.payroll.entity.PayrollFile;
import com.payroll.entity.VariableItem;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.OverallStatus;
import com.payroll.integration.PayrollSystemClient;
import com.payroll.integration.PayrollTransferRequest;
import com.payroll.integration.PayrollTransferRequest.Element;
import com.payroll.integration.PayrollTransferRequest.Employe;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.AuditLogRepository;
import com.payroll.repository.PayrollFileRepository;
import com.payroll.repository.VariableItemRepository;

@Service
public class TransferService {

    private final PayrollFileRepository files;
    private final VariableItemRepository items;
    private final AppUserRepository users;
    private final AuditLogRepository audit;
    private final PayrollSystemClient client;
    private final TransactionTemplate tx;
    private final BigDecimal monthlyHours;
    private final ApplicationEventPublisher events;

    public TransferService(PayrollFileRepository files, VariableItemRepository items,
                           AppUserRepository users, AuditLogRepository audit,
                           PayrollSystemClient client, PlatformTransactionManager txManager, ApplicationEventPublisher events,
                           @Value("${payroll.monthly-hours}") BigDecimal monthlyHours) {
        this.files = files;
        this.items = items;
        this.users = users;
        this.audit = audit;
        this.client = client;
        this.tx = new TransactionTemplate(txManager);
        this.monthlyHours = monthlyHours;
        this.events = events;
    }

    // Pas de @Transactional ici : on ouvre des transactions courtes à la main (voir plus bas)
    public PayrollFileDto transfer(Integer fileId, Integer userId) {
        // 1. courte transaction : contrôles et construction du message
        PayrollTransferRequest request = tx.execute(status -> prepare(fileId));

        // 2. appel externe, sans transaction ouverte
        PayrollSystemClient.Outcome outcome = client.send(request);

        // 3. courte transaction : enregistrement du résultat
        return tx.execute(status -> record(fileId, userId, outcome));
    }

    private PayrollTransferRequest prepare(Integer fileId) {
        PayrollFile file = files.findById(fileId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable : " + fileId));
        if (file.getOverallStatus() != OverallStatus.VALIDATED
                && file.getOverallStatus() != OverallStatus.TRANSFER_FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un dossier validé (ou en échec de transfert) peut être transféré (statut actuel : "
                    + file.getOverallStatus() + ")");
        }
        Employee employee = file.getEmployee();
        List<Element> elements = items.findByPayrollFileId(fileId).stream()
                .filter(i -> i.getStatus() == ItemStatus.APPROVED)
                .map(i -> toElement(i, employee.getBaseSalary()))
                .toList();
        return new PayrollTransferRequest(
                file.getId(),
                new Employe(employee.getEmployeeNumber(), employee.getLastName(), employee.getFirstName()),
                file.getPeriod(),
                elements,
                employee.getBaseSalary());
    }

    private Element toElement(VariableItem item, BigDecimal baseSalary) {
        return switch (item.getType()) {
            case OVERTIME -> new Element("OVERTIME", null, item.getAmountOrDuration(),
                    baseSalary.divide(monthlyHours, 2, RoundingMode.HALF_UP));
            case ABSENCE -> new Element("ABSENCE", null, item.getAmountOrDuration(), null);
            default -> new Element(item.getType().name(), item.getAmountOrDuration(), null, null);
        };
    }

    private PayrollFileDto record(Integer fileId, Integer userId, PayrollSystemClient.Outcome outcome) {
        PayrollFile file = files.findById(fileId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Dossier introuvable : " + fileId));
        // Le dossier a pu changer pendant l'appel externe (réouverture par RH, par exemple)
        if (file.getOverallStatus() != OverallStatus.VALIDATED
                && file.getOverallStatus() != OverallStatus.TRANSFER_FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Le dossier a changé de statut pendant le transfert (statut actuel : "
                    + file.getOverallStatus() + ")");
        }

        AuditLog log = new AuditLog();
        log.setUser(users.getReferenceById(userId));
        log.setTarget("payroll_file:" + fileId);
        if (outcome.success()) {
            file.setOverallStatus(OverallStatus.TRANSFERRED);
            file.setTransferredAt(LocalDateTime.now());
            file.setExternalReference(outcome.reference());
            log.setAction("TRANSFER_SUCCESS");
            log.setDetails(outcome.reference());
        } else {
            file.setOverallStatus(OverallStatus.TRANSFER_FAILED);
            log.setAction("TRANSFER_FAILED");
            String error = outcome.error();
            log.setDetails(error != null && error.length() > 500 ? error.substring(0, 500) : error);
        }
        audit.save(log);
        events.publishEvent(new PayrollFileEvent(
                outcome.success() ? PayrollFileEvent.Type.TRANSFERRED : PayrollFileEvent.Type.TRANSFER_FAILED,
                fileId, userId));
        return PayrollFileDto.from(file);
    }
}