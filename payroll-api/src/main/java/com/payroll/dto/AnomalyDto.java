package com.payroll.dto;

import java.time.LocalDateTime;

import com.payroll.entity.Anomaly;
import com.payroll.enums.AnomalyStatus;

public record AnomalyDto(
        Integer id,
        Integer payrollFileId,
        String period,
        Integer employeeId,
        String employeeName,
        String comment,
        AnomalyStatus status,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt) {

    public static AnomalyDto from(Anomaly a) {
        return new AnomalyDto(
                a.getId(),
                a.getPayrollFile().getId(),
                a.getPayrollFile().getPeriod(),
                a.getEmployee().getId(),
                a.getEmployee().getFirstName() + " " + a.getEmployee().getLastName(),
                a.getComment(),
                a.getStatus(),
                a.getCreatedAt(),
                a.getResolvedAt());
    }
}