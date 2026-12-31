package com.payroll.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AnomalyRequest(
        @NotNull(message = "Le dossier est obligatoire") Integer payrollFileId,
        @NotBlank(message = "Le commentaire est obligatoire")
        @Size(max = 1000, message = "1000 caractères maximum") String comment) {
}