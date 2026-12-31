package com.payroll.dto;

import java.time.LocalDateTime;

import com.payroll.entity.Employee;
import com.payroll.entity.Validation;
import com.payroll.enums.Decision;
import com.payroll.enums.ValidationLevel;

public record ValidationDto(Integer id, ValidationLevel level, Decision decision,
                            String comment, String userName, LocalDateTime validatedAt) {

    public static ValidationDto from(Validation v) {
        Employee e = v.getUser().getEmployee();
        String name = e == null ? v.getUser().getUsername() : e.getFirstName() + " " + e.getLastName();
        return new ValidationDto(v.getId(), v.getLevel(), v.getDecision(), v.getComment(), name,
                v.getValidatedAt());
    }
}