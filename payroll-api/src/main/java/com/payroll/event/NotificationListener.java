package com.payroll.event;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.entity.Notification;
import com.payroll.entity.PayrollFile;
import com.payroll.enums.Role;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.NotificationRepository;
import com.payroll.repository.PayrollFileRepository;

@Component
public class NotificationListener {

    private final PayrollFileRepository files;
    private final AppUserRepository users;
    private final NotificationRepository notifications;

    public NotificationListener(PayrollFileRepository files, AppUserRepository users,
                                NotificationRepository notifications) {
        this.files = files;
        this.users = users;
        this.notifications = notifications;
    }

    // Exécuté dans la même transaction que l'action : si l'une échoue, tout est annulé
    @EventListener
    public void on(PayrollFileEvent event) {
        PayrollFile file = files.findById(event.fileId()).orElse(null);
        if (file == null) {
            return;
        }
        Employee employee = file.getEmployee();
        String dossier = employee.getFirstName() + " " + employee.getLastName()
                + " (" + file.getPeriod() + ")";

        switch (event.type()) {
            case SUBMITTED -> notify(
                    users.findByRoleAndEmployee_Department_Id(Role.MANAGER, employee.getDepartment().getId()),
                    file, "FILE_SUBMITTED", "Dossier de " + dossier + " en attente de votre validation");
            case MANAGER_APPROVED -> notify(users.findByRole(Role.HR), file, "MANAGER_APPROVED",
                    "Le responsable a validé le dossier de " + dossier + " : à consolider");
            case REJECTED -> notify(users.findByRole(Role.HR), file, "FILE_REJECTED",
                    "Dossier de " + dossier + " rejeté : à corriger");
            case CONSOLIDATED -> notify(users.findByRole(Role.ACCOUNTING), file, "FILE_CONSOLIDATED",
                    "Dossier de " + dossier + " en attente de validation comptable");
            case TRANSFERRED -> {
                List<AppUser> recipients = new ArrayList<>(users.findByRole(Role.HR));
                users.findByEmployee_Id(employee.getId()).ifPresent(recipients::add);
                notify(recipients, file, "FILE_TRANSFERRED",
                        "Le dossier de " + dossier + " a été transféré au système de paie");
            }
            case TRANSFER_FAILED -> {
                List<AppUser> recipients = new ArrayList<>(users.findByRole(Role.ACCOUNTING));
                recipients.addAll(users.findByRole(Role.ADMIN));
                notify(recipients, file, "TRANSFER_FAILED",
                        "Échec du transfert du dossier de " + dossier + " : à relancer");
            }
        }
    }

    private void notify(List<AppUser> recipients, PayrollFile file, String type, String message) {
        for (AppUser user : recipients) {
            Notification notification = new Notification();
            notification.setUser(user);
            notification.setPayrollFile(file);
            notification.setType(type);
            notification.setMessage(message);
            notifications.save(notification);
        }
    }
}