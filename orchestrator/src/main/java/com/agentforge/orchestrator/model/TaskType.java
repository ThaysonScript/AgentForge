package com.agentforge.orchestrator.model;

public enum TaskType {
    CODE_GENERATION("Generate code from specification"),
    CODE_REVIEW("Review code changes"),
    CODE_REFACTOR("Refactor existing code"),
    BUG_FIX("Fix reported bug"),
    TEST_GENERATION("Generate unit/integration tests"),
    TEST_EXECUTION("Run test suite"),
    DOCUMENTATION("Generate/update documentation"),
    DEPENDENCY_UPDATE("Update project dependencies"),
    SECURITY_AUDIT("Security vulnerability scan"),
    PERFORMANCE_ANALYSIS("Analyze performance bottlenecks"),
    DEPLOYMENT("Deploy to environment"),
    INFRASTRUCTURE_PROVISION("Provision infrastructure"),
    CUSTOM("Custom task type");

    private final String description;

    TaskType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public AgentRole getDefaultRole() {
        return switch (this) {
            case CODE_GENERATION, CODE_REFACTOR, BUG_FIX, DOCUMENTATION, DEPENDENCY_UPDATE -> AgentRole.DEVELOPER;
            case CODE_REVIEW, SECURITY_AUDIT -> AgentRole.REVIEWER;
            case TEST_GENERATION, TEST_EXECUTION, PERFORMANCE_ANALYSIS -> AgentRole.TESTER;
            case DEPLOYMENT, INFRASTRUCTURE_PROVISION -> AgentRole.DEVOPS;
            case CUSTOM -> AgentRole.CUSTOM;
        };
    }
}