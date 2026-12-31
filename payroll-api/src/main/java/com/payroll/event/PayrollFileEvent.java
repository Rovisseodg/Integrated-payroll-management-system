package com.payroll.event;

public record PayrollFileEvent(Type type, Integer fileId, Integer actorUserId) {

    public enum Type {
        SUBMITTED, MANAGER_APPROVED, REJECTED, CONSOLIDATED, TRANSFERRED, TRANSFER_FAILED
    }
}