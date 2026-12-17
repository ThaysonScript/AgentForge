package com.agentforge.orchestrator.model;

public enum AgentRole {
    DEVELOPER("Developer", "Implements features, fixes bugs, writes tests"),
    REVIEWER("Code Reviewer", "Reviews code, architecture, security"),
    TESTER("QA/Tester", "Runs tests, validates functionality"),
    DEVOPS("DevOps", "Manages infrastructure, pipelines, builds"),
    CUSTOM("Custom", "Custom role with defined permissions");

    private final String displayName;
    private final String description;

    AgentRole(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}