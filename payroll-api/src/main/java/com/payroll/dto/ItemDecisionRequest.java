package com.payroll.dto;

import com.payroll.enums.ItemStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ItemDecisionRequest(
        @NotNull(message = "La décision est obligatoire") ItemStatus status,
        @Size(max = 500, message = "500 caractères maximum") String comment) {
}