package com.payroll.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.entity.PayrollFile;
import com.payroll.repository.AppUserRepository;

// La règle d'accès en lecture aux dossiers : un seul endroit, utilisé par tous les services
@Component
public class FileAccess {

    private final AppUserRepository users;

    public FileAccess(AppUserRepository users) {
        this.users = users;
    }

    public AppUser userOf(Integer userId) {
        return users.findById(userId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu"));
    }

    // À appeler dans une transaction (le département de l'employé est chargé à la demande)
    public boolean canRead(AppUser user, PayrollFile file) {
        Employee me = user.getEmployee();
        Employee owner = file.getEmployee();
        return switch (user.getRole()) {
            case HR, ACCOUNTING, ADMIN -> true;
            case MANAGER -> me != null
                    && me.getDepartment().getId().equals(owner.getDepartment().getId());
            case EMPLOYEE -> me != null && me.getId().equals(owner.getId());
        };
    }

    public void requireRead(Integer userId, PayrollFile file) {
        if (!canRead(userOf(userId), file)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous n'avez pas accès à ce dossier");
        }
    }
}