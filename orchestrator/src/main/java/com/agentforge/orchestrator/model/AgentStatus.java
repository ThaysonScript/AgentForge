package com.agentforge.orchestrator.model;

public enum AgentStatus {
    CREATING("Creating container and resources"),
    STARTING("Starting agent process"),
    RUNNING("Agent is running and healthy"),
    STOPPING("Gracefully stopping agent"),
    STOPPED("Agent stopped"),
    ERROR("Agent encountered an error"),
    UNHEALTHY("Agent health check failed"),
    RESTARTING("Restarting agent"),
    DELETING("Cleaning up resources");

    private final String description;

    AgentStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTerminal() {
        return this == STOPPED || this == ERROR;
    }

    public boolean isTransitional() {
        return this == CREATING || this == STARTING || this == STOPPING || this == RESTARTING || this == DELETING;
    }
}