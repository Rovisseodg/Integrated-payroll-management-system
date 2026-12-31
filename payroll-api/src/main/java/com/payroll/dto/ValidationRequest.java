package com.payroll.dto;

import com.payroll.enums.Decision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ValidationRequest(
        @NotNull(message = "La décision est obligatoire") Decision decision,
        @Size(max = 500, message = "500 caractères maximum") String comment) {
}