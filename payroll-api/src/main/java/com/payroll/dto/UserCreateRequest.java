package com.payroll.dto;

import com.payroll.enums.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @NotBlank(message = "Le nom d'utilisateur est obligatoire")
        @Size(min = 3, max = 50, message = "Nom d'utilisateur : 3 à 50 caractères") String username,
        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Mot de passe : 8 à 72 caractères") String password,
        @NotNull(message = "Le rôle est obligatoire") Role role,
        Integer employeeId) {
}