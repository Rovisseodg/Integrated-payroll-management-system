package com.payroll.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.dto.EmployeeDto;
import com.payroll.dto.UserAccountDto;
import com.payroll.dto.UserCreateRequest;
import com.payroll.entity.AppUser;
import com.payroll.entity.AuditLog;
import com.payroll.entity.Employee;
import com.payroll.enums.Role;
import com.payroll.repository.AppUserRepository;
import com.payroll.repository.AuditLogRepository;
import com.payroll.repository.EmployeeRepository;

@Service
public class UserAdminService {

    private final AppUserRepository users;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogRepository audit;

    public UserAdminService(AppUserRepository users, EmployeeRepository employees,
                            PasswordEncoder passwordEncoder, AuditLogRepository audit) {
        this.users = users;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<UserAccountDto> list() {
        return users.findAll(Sort.by("id")).stream().map(UserAccountDto::from).toList();
    }

    // Les employés actifs qui n'ont pas encore de compte
    @Transactional(readOnly = true)
    public List<EmployeeDto> employeesWithoutAccount() {
        Set<Integer> linked = users.findAll().stream()
                .filter(u -> u.getEmployee() != null)
                .map(u -> u.getEmployee().getId())
                .collect(Collectors.toSet());
        return employees.findAllWithDepartment().stream()
                .filter(Employee::isActive)
                .filter(e -> !linked.contains(e.getId()))
                .map(EmployeeDto::from).toList();
    }

    @Transactional
    public UserAccountDto create(UserCreateRequest r, Integer adminId) {
        if (users.existsByUsername(r.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce nom d'utilisateur existe déjà");
        }
        Employee employee = null;
        if (r.employeeId() != null) {
            employee = employees.findById(r.employeeId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employé introuvable : " + r.employeeId()));
            if (!employee.isActive()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Impossible de créer un compte pour un employé désactivé");
            }
            if (users.findByEmployee_Id(employee.getId()).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet employé a déjà un compte");
            }
        }
        if (r.role() != Role.ADMIN && employee == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un compte de ce rôle doit être lié à un employé");
        }

        AppUser user = new AppUser();
        user.setUsername(r.username().trim());
        user.setPasswordHash(passwordEncoder.encode(r.password()));
        user.setRole(r.role());
        user.setEmployee(employee);
        users.save(user);
        logAction(adminId, "USER_CREATED", user.getId(), "rôle " + r.role());
        return UserAccountDto.from(user);
    }

    @Transactional
    public UserAccountDto changeRole(Integer id, Role role, Integer adminId) {
        AppUser user = getOrThrow(id);
        if (user.getId().equals(adminId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous ne pouvez pas modifier votre propre rôle");
        }
        if (role != Role.ADMIN && user.getEmployee() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ce compte n'est lié à aucun employé : seul le rôle Administrateur est possible");
        }
        if (user.getRole() == Role.ADMIN && role != Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Il doit rester au moins un administrateur");
        }
        String previous = user.getRole().name();
        user.setRole(role);
        logAction(adminId, "USER_ROLE_CHANGED", id, previous + " -> " + role);
        return UserAccountDto.from(user);
    }

    @Transactional
    public void resetPassword(Integer id, String newPassword, Integer adminId) {
        AppUser user = getOrThrow(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        logAction(adminId, "USER_PASSWORD_RESET", id, null); // jamais de mot de passe dans le journal
    }

    private AppUser getOrThrow(Integer id) {
        return users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable : " + id));
    }

    private void logAction(Integer adminId, String action, Integer userId, String details) {
        AuditLog log = new AuditLog();
        log.setUser(users.getReferenceById(adminId));
        log.setAction(action);
        log.setTarget("app_user:" + userId);
        log.setDetails(details);
        audit.save(log);
    }
}