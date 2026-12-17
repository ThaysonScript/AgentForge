package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.AgentRole;
import lombok.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponse {

    private UUID id;
    private String name;
    private String description;
    private String gitUrl;
    private String gitBranch;
    private UUID gitCredentialsId;
    private String workspacePath;
    private UUID ownerId;
    private AgentRole defaultAgentRole;
    private Map<String, Object> settings;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastAccessedAt;
}