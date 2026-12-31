package com.payroll.dto;

import java.time.LocalDateTime;

import com.payroll.entity.PayrollFile;
import com.payroll.enums.OverallStatus;

public record PayrollFileDto(
        Integer id,
        Integer employeeId,
        String employeeName,
        String period,
        OverallStatus status,
        LocalDateTime createdAt,
        LocalDateTime transferredAt,
        String externalReference) {

    public static PayrollFileDto from(PayrollFile f) {
        return new PayrollFileDto(
                f.getId(),
                f.getEmployee().getId(),
                f.getEmployee().getFirstName() + " " + f.getEmployee().getLastName(),
                f.getPeriod(),
                f.getOverallStatus(),
                f.getCreatedAt(),
                f.getTransferredAt(),
                f.getExternalReference());
    }
}