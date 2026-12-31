package com.payroll.dto;

import java.math.BigDecimal;

import com.payroll.entity.Employee;

public record EmployeeDto(Integer id, String employeeNumber, String lastName, String firstName,
                          String email, String department, String jobTitle,
                          BigDecimal baseSalary, boolean active) {

    public static EmployeeDto from(Employee e) {
        return new EmployeeDto(e.getId(), e.getEmployeeNumber(), e.getLastName(), e.getFirstName(),
                e.getEmail(), e.getDepartment().getName(), e.getJobTitle(),
                e.getBaseSalary(), e.isActive());
    }
}
