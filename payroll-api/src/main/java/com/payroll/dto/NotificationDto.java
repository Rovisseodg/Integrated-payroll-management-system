package com.payroll.dto;

import java.time.LocalDateTime;

import com.payroll.entity.Notification;

public record NotificationDto(
        Integer id,
        Integer payrollFileId,
        String type,
        String message,
        boolean read,
        LocalDateTime sentAt) {

    public static NotificationDto from(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getPayrollFile() == null ? null : n.getPayrollFile().getId(),
                n.getType(),
                n.getMessage(),
                n.isRead(),
                n.getSentAt());
    }
}