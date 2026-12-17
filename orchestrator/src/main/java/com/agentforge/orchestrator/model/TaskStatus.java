package com.agentforge.orchestrator.model;

public enum TaskStatus {
    PENDING("Waiting to be picked up"),
    QUEUED("Queued for execution"),
    ASSIGNED("Assigned to agent"),
    RUNNING("Currently executing"),
    WAITING_APPROVAL("Waiting for human approval"),
    COMPLETED("Completed successfully"),
    FAILED("Failed with error"),
    CANCELLED("Cancelled by user"),
    TIMED_OUT("Execution timed out"),
    RETRYING("Retrying after failure");

    private final String description;

    TaskStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED || this == TIMED_OUT;
    }

    public boolean isActive() {
        return this == RUNNING || this == WAITING_APPROVAL || this == RETRYING;
    }
}