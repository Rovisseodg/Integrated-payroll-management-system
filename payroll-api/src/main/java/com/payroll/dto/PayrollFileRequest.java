package com.payroll.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PayrollFileRequest(
        @NotNull(message = "L'employé est obligatoire") Integer employeeId,
        @NotBlank(message = "La période est obligatoire")
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Format attendu : AAAA-MM")
        String period) {
}