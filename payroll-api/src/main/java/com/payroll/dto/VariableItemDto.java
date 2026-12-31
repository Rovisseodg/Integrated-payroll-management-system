package com.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.payroll.entity.VariableItem;
import com.payroll.enums.ItemStatus;
import com.payroll.enums.ItemType;

public record VariableItemDto(
        Integer id,
        Integer payrollFileId,
        Integer employeeId,
        ItemType type,
        BigDecimal amountOrDuration,
        LocalDate date,
        ItemStatus status) {

    public static VariableItemDto from(VariableItem i) {
        return new VariableItemDto(
                i.getId(),
                i.getPayrollFile().getId(),
                i.getEmployee().getId(),
                i.getType(),
                i.getAmountOrDuration(),
                i.getPeriod(),
                i.getStatus());
    }
}