package com.payroll.web;

import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Validator;

// Applique aux formulaires les mêmes règles de validation que l'API
@Component
public class RequestChecker {

    private final Validator validator;

    public RequestChecker(Validator validator) {
        this.validator = validator;
    }

    public void check(Object request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, violations.stream()
                    .map(v -> v.getMessage()).sorted().collect(Collectors.joining(" ; ")));
        }
    }
}