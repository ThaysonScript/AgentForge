package com.agentforge.orchestrator.model;

public enum AuditAction {
    // Authentication
    LOGIN("User login"),
    LOGOUT("User logout"),
    LOGIN_FAILED("Failed login attempt"),
    TOKEN_REFRESH("Token refreshed"),

    // User management
    USER_CREATE("User created"),
    USER_UPDATE("User updated"),
    USER_DELETE("User deleted"),
    USER_ROLE_CHANGE("User role changed"),

    // Project management
    PROJECT_CREATE("Project created"),
    PROJECT_UPDATE("Project updated"),
    PROJECT_DELETE("Project deleted"),
    PROJECT_ACCESS("Project accessed"),

    // Agent management
    AGENT_CREATE("Agent created"),
    AGENT_START("Agent started"),
    AGENT_STOP("Agent stopped"),
    AGENT_RESTART("Agent restarted"),
    AGENT_DELETE("Agent deleted"),
    AGENT_CONFIG_UPDATE("Agent configuration updated"),
    AGENT_HEARTBEAT("Agent heartbeat"),
    AGENT_ERROR("Agent error reported"),

    // Task management
    TASK_CREATE("Task created"),
    TASK_UPDATE("Task updated"),
    TASK_ASSIGN("Task assigned to agent"),
    TASK_START("Task started"),
    TASK_COMPLETE("Task completed"),
    TASK_FAIL("Task failed"),
    TASK_CANCEL("Task cancelled"),
    TASK_RETRY("Task retried"),
    TASK_TIMEOUT("Task timed out"),
    TASK_APPROVAL_REQUESTED("Task approval requested"),
    TASK_APPROVE("Task approved"),
    TASK_REJECT("Task rejected"),

    // Permissions
    PERMISSION_GRANT("Permission granted"),
    PERMISSION_REVOKE("Permission revoked"),
    PERMISSION_DENIED("Permission denied"),

    // Network/Security
    NETWORK_ACCESS_ALLOWED("Network access allowed"),
    NETWORK_ACCESS_DENIED("Network access denied"),
    VPN_CONNECT("VPN connected"),
    VPN_DISCONNECT("VPN disconnected"),
    FIREWALL_RULE_CHANGE("Firewall rule changed"),

    // System
    SYSTEM_START("System started"),
    SYSTEM_SHUTDOWN("System shutdown"),
    CONFIG_CHANGE("Configuration changed"),
    BACKUP_CREATED("Backup created"),
    RESTORE_PERFORMED("Restore performed");

    private final String description;

    AuditAction(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}