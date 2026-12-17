package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.AgentPermissions;
import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import lombok.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentResponse {

    private UUID id;
    private String name;
    private AgentRole role;
    private AgentStatus status;
    private UUID projectId;
    private String containerId;
    private String containerName;
    private String dockerImage;
    private String workspacePath;
    private Map<String, String> environment;
    private Map<String, Object> resources;
    private AgentPermissions permissions;
    private Integer opencodePort;
    private Instant lastHeartbeat;
    private String errorMessage;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant startedAt;
    private Instant stoppedAt;
}