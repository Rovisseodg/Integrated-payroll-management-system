package com.payroll.security;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static Integer id(Jwt jwt) {
        Number uid = jwt.getClaim("uid");
        return uid.intValue();
    }
}