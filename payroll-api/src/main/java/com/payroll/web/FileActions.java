package com.payroll.web;

import com.payroll.enums.OverallStatus;
import com.payroll.enums.Role;

public record FileActions(boolean submit, boolean consolidate, boolean reopen,
                          boolean managerReview, boolean accountingValidate, boolean retryTransfer,
                          boolean editItems, boolean reportAnomaly) {

    public static FileActions of(Role role, OverallStatus status) {
        return new FileActions(
                role == Role.HR && status == OverallStatus.DRAFT,
                role == Role.HR && status == OverallStatus.PENDING_MANAGER,
                role == Role.HR && status != OverallStatus.DRAFT && status != OverallStatus.TRANSFERRED,
                role == Role.MANAGER && status == OverallStatus.PENDING_MANAGER,
                role == Role.ACCOUNTING && status == OverallStatus.PENDING_ACCOUNTING,
                role == Role.ACCOUNTING
                        && (status == OverallStatus.VALIDATED || status == OverallStatus.TRANSFER_FAILED),
                role == Role.HR && status == OverallStatus.DRAFT,
                role == Role.EMPLOYEE);
    }
}