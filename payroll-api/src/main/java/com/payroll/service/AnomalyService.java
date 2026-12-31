package com.payroll.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import com.payroll.event.PayrollFileEvent;
import com.payroll.dto.AnomalyDto;
import com.payroll.dto.AnomalyRequest;
import com.payroll.entity.Anomaly;
import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.entity.Notification;
import com.payroll.entity.PayrollFile;
import com.payroll.enums.AnomalyStatus;
import com.payroll.enums.Role;
import com.payroll.repository.AnomalyRepository;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.NotificationRepository;
import com.payroll.repository.PayrollFileRepository;

@Service
public class AnomalyService {

    private final AnomalyRepository anomalies;
    private final PayrollFileRepository files;
    private final AppUserRepository users;
    private final NotificationRepository notifications;

    public AnomalyService(AnomalyRepository anomalies, PayrollFileRepository files,
                          AppUserRepository users, NotificationRepository notifications) {
        this.anomalies = anomalies;
        this.files = files;
        this.users = users;
        this.notifications = notifications;
    }

    @Transactional
    public AnomalyDto create(AnomalyRequest request, Integer userId) {
        AppUser user = users.findById(userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
        Employee me = user.getEmployee();
        if (me == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Votre compte n'est lié à aucun employé");
        }
        PayrollFile file = files.findById(request.payrollFileId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Dossier introuvable : " + request.payrollFileId()));
        if (!file.getEmployee().getId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vous ne pouvez signaler une anomalie que sur votre propre dossier");
        }

        Anomaly anomaly = new Anomaly();
        anomaly.setPayrollFile(file);
        anomaly.setEmployee(me);
        anomaly.setComment(request.comment());
        anomalies.save(anomaly);

        // Notification de chaque compte RH
        String message = "Anomalie signalée par " + me.getFirstName() + " " + me.getLastName()
                + " sur le dossier " + file.getPeriod();
        for (AppUser hr : users.findByRole(Role.HR)) {
            Notification notification = new Notification();
            notification.setUser(hr);
            notification.setPayrollFile(file);
            notification.setType("ANOMALY_REPORTED");
            notification.setMessage(message);
            notifications.save(notification);
        }
        return AnomalyDto.from(anomaly);
    }

    @Transactional(readOnly = true)
    public List<AnomalyDto> list(AnomalyStatus status) {
        List<Anomaly> result = status == null
                ? anomalies.findAllByOrderByIdAsc()
                : anomalies.findByStatusOrderByIdAsc(status);
        return result.stream().map(AnomalyDto::from).toList();
    }

    @Transactional
    public AnomalyDto resolve(Integer id, Integer userId) {
        Anomaly anomaly = anomalies.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Anomalie introuvable : " + id));
        if (anomaly.getStatus() == AnomalyStatus.RESOLVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette anomalie est déjà résolue");
        }
        anomaly.setStatus(AnomalyStatus.RESOLVED);
        anomaly.setResolvedAt(LocalDateTime.now());
        anomaly.setResolvedBy(users.getReferenceById(userId));
        return AnomalyDto.from(anomaly);
    }
    
    // Les anomalies signalées par l'utilisateur connecté (pour un employé)
    @Transactional(readOnly = true)
    public List<AnomalyDto> listMine(Integer userId) {
        AppUser user = users.findById(userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
        Employee me = user.getEmployee();
        if (me == null) {
            return List.of();
        }
        return anomalies.findByEmployeeIdOrderByIdAsc(me.getId()).stream().map(AnomalyDto::from).toList();
    }
}