package com.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.payroll.enums.ItemType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record VariableItemRequest(
        @NotNull(message = "Le dossier est obligatoire") Integer payrollFileId,
        @NotNull(message = "Le type est obligatoire") ItemType type,
        @NotNull @PositiveOrZero(message = "Doit être positif ou nul") BigDecimal amountOrDuration,
        @NotNull(message = "La date est obligatoire") LocalDate date) {
}