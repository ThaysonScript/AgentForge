package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.AgentPermissions;
import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentUpdateRequest {

    private String name;

    private String dockerImage;

    private String workspacePath;

    private Map<String, String> environment;

    private Map<String, Object> resources;

    private AgentPermissions permissions;
}