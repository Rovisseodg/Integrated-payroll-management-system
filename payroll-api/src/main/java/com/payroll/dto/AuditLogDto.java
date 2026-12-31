package com.payroll.dto;

import java.time.LocalDateTime;

import com.payroll.entity.AuditLog;
import com.payroll.entity.Employee;

public record AuditLogDto(Integer id, String userName, String action, String target,
                          LocalDateTime performedAt, String details) {

    public static AuditLogDto from(AuditLog a) {
        String name = "Système";
        if (a.getUser() != null) {
            Employee e = a.getUser().getEmployee();
            name = e == null ? a.getUser().getUsername() : e.getFirstName() + " " + e.getLastName();
        }
        return new AuditLogDto(a.getId(), name, a.getAction(), a.getTarget(), a.getPerformedAt(), a.getDetails());
    }
}