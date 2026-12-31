package com.payroll.dto;

import com.payroll.enums.Role;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        String username,
        Role role) {
}