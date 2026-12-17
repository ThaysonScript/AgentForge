package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.AgentPermissions;
import com.agentforge.orchestrator.model.AgentRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentCreateRequest {

    @NotBlank
    private String name;

    @NotNull
    private AgentRole role;

    @NotNull
    private UUID projectId;

    private String dockerImage;

    private String workspacePath;

    private Map<String, String> environment;

    private Map<String, Object> resources;

    private AgentPermissions permissions;
}