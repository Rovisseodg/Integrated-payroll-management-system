package com.payroll.dto;

import com.payroll.entity.AppUser;
import com.payroll.entity.Employee;
import com.payroll.enums.Role;

public record UserAccountDto(Integer id, String username, Role role, Integer employeeId,
                             String employeeName, boolean employeeActive) {

    public static UserAccountDto from(AppUser u) {
        Employee e = u.getEmployee();
        return new UserAccountDto(u.getId(), u.getUsername(), u.getRole(),
                e == null ? null : e.getId(),
                e == null ? "-" : e.getFirstName() + " " + e.getLastName(),
                e == null || e.isActive());
    }
}