package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.AgentRole;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectCreateRequest {

    @NotBlank
    private String name;

    private String description;

    private String gitUrl;

    private String gitBranch;

    private UUID gitCredentialsId;

    private String workspacePath;

    private AgentRole defaultAgentRole;

    private Map<String, Object> settings;
}