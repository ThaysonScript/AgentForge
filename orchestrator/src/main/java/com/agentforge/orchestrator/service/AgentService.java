package com.agentforge.orchestrator.service;

import com.agentforge.orchestrator.dto.AgentCreateRequest;
import com.agentforge.orchestrator.dto.AgentResponse;
import com.agentforge.orchestrator.dto.AgentUpdateRequest;
import com.agentforge.orchestrator.entity.Agent;
import com.agentforge.orchestrator.entity.Project;
import com.agentforge.orchestrator.exception.ResourceNotFoundException;
import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import com.agentforge.orchestrator.model.AgentPermissions;
import com.agentforge.orchestrator.model.AuditAction;
import com.agentforge.orchestrator.repository.AgentRepository;
import com.agentforge.orchestrator.repository.ProjectRepository;
import com.agentforge.orchestrator.util.Tx;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AgentService {

    private final AgentRepository agentRepository;
    private final ProjectRepository projectRepository;
    private final DockerAgentService dockerAgentService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public Page<AgentResponse> getAllAgents(UUID projectId, AgentRole role, AgentStatus status, Pageable pageable) {
        if (projectId != null && role != null) {
            return agentRepository.findByProjectIdAndRole(projectId, role, pageable).map(this::toResponse);
        } else if (projectId != null) {
            return agentRepository.findByProjectId(projectId, pageable).map(this::toResponse);
        } else if (role != null) {
            return agentRepository.findByRole(role, pageable).map(this::toResponse);
        } else if (status != null) {
            return agentRepository.findByStatus(status, pageable).map(this::toResponse);
        }
        return agentRepository.findAll(pageable).map(this::toResponse);
    }

    public AgentResponse getAgentById(UUID id) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));
        return toResponse(agent);
    }

    public AgentResponse createAgent(AgentCreateRequest request, UUID userId) {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + request.getProjectId()));

        if (agentRepository.existsByNameAndProjectId(request.getName(), request.getProjectId())) {
            throw new IllegalArgumentException("Agent with name '" + request.getName() + "' already exists in project");
        }

        AgentPermissions permissions = request.getPermissions() != null
                ? request.getPermissions()
                : AgentPermissions.forRole(request.getRole());

        Agent agent = Agent.builder()
                .name(request.getName())
                .role(request.getRole())
                .projectId(request.getProjectId())
                .dockerImage(request.getDockerImage() != null ? request.getDockerImage() : getDefaultImage(request.getRole()))
                .workspacePath(request.getWorkspacePath() != null ? request.getWorkspacePath() : "/workspace/" + request.getProjectId())
                .environment(request.getEnvironment() != null ? request.getEnvironment() : Map.of())
                .resourcesJson(serialize(request.getResources()))
                .permissionsJson(serialize(permissions))
                .status(AgentStatus.CREATING)
                .build();

        agent = agentRepository.save(agent);

        auditService.log(AuditAction.AGENT_CREATE, "Agent", agent.getId().toString(), agent.getName(),
                null, agent, userId, null, true, null);

        // Criação do container somente após o commit da transação
        final UUID agentId = agent.getId();
        Tx.afterCommit(() -> dockerAgentService.createContainerAsync(agentId));

        return toResponse(agent);
    }

    public AgentResponse updateAgent(UUID id, AgentUpdateRequest request, UUID userId) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));

        Agent oldAgent = cloneAgent(agent);

        if (request.getName() != null && !request.getName().equals(agent.getName())) {
            if (agentRepository.existsByNameAndProjectId(request.getName(), agent.getProjectId())) {
                throw new IllegalArgumentException("Agent with name '" + request.getName() + "' already exists in project");
            }
            agent.setName(request.getName());
        }

        if (request.getDockerImage() != null) {
            agent.setDockerImage(request.getDockerImage());
        }

        if (request.getWorkspacePath() != null) {
            agent.setWorkspacePath(request.getWorkspacePath());
        }

        if (request.getEnvironment() != null) {
            agent.setEnvironment(request.getEnvironment());
        }

        if (request.getResources() != null) {
            agent.setResourcesJson(serialize(request.getResources()));
        }

        if (request.getPermissions() != null) {
            agent.setPermissionsJson(serialize(request.getPermissions()));
        }

        agent = agentRepository.save(agent);

        auditService.log(AuditAction.AGENT_CONFIG_UPDATE, "Agent", agent.getId().toString(), agent.getName(),
                oldAgent, agent, userId, null, true, null);

        return toResponse(agent);
    }

    public void deleteAgent(UUID id, UUID userId) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));

        Agent oldAgent = cloneAgent(agent);

        final String containerId = agent.getContainerId();
        agent.setStatus(AgentStatus.DELETING);
        agentRepository.save(agent);

        Tx.afterCommit(() -> dockerAgentService.deleteContainerByIdAsync(containerId));

        auditService.log(AuditAction.AGENT_DELETE, "Agent", agent.getId().toString(), agent.getName(),
                oldAgent, null, userId, null, true, null);

        agentRepository.delete(agent);
    }

    public AgentResponse startAgent(UUID id, UUID userId) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));

        if (agent.getStatus() == AgentStatus.RUNNING) {
            return toResponse(agent);
        }

        Agent oldAgent = cloneAgent(agent);
        agent.setStatus(AgentStatus.STARTING);
        agentRepository.save(agent);

        dockerAgentService.startContainerAsync(agent.getId());

        auditService.log(AuditAction.AGENT_START, "Agent", agent.getId().toString(), agent.getName(),
                oldAgent, agent, userId, null, true, null);

        return toResponse(agent);
    }

    public AgentResponse stopAgent(UUID id, UUID userId) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));

        if (agent.getStatus() == AgentStatus.STOPPED) {
            return toResponse(agent);
        }

        Agent oldAgent = cloneAgent(agent);
        agent.setStatus(AgentStatus.STOPPING);
        agentRepository.save(agent);

        dockerAgentService.stopContainerAsync(agent.getId());

        auditService.log(AuditAction.AGENT_STOP, "Agent", agent.getId().toString(), agent.getName(),
                oldAgent, agent, userId, null, true, null);

        return toResponse(agent);
    }

    public AgentResponse restartAgent(UUID id, UUID userId) {
        Agent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + id));

        Agent oldAgent = cloneAgent(agent);
        agent.setStatus(AgentStatus.RESTARTING);
        agentRepository.save(agent);

        dockerAgentService.restartContainerAsync(agent.getId());

        auditService.log(AuditAction.AGENT_RESTART, "Agent", agent.getId().toString(), agent.getName(),
                oldAgent, agent, userId, null, true, null);

        return toResponse(agent);
    }

    public void handleHeartbeat(UUID agentId, Map<String, Object> healthData) {
        Agent agent = agentRepository.findById(agentId).orElse(null);
        if (agent != null) {
            agent.setLastHeartbeat(Instant.now());
            agent.setStatus(AgentStatus.RUNNING);
            agent.setErrorMessage(null);
            agentRepository.save(agent);
        }
    }

    public void handleAgentError(UUID agentId, String errorMessage) {
        Agent agent = agentRepository.findById(agentId).orElse(null);
        if (agent != null) {
            agent.setStatus(AgentStatus.ERROR);
            agent.setErrorMessage(errorMessage);
            agentRepository.save(agent);
        }
    }

    public List<AgentResponse> getAgentsForProject(UUID projectId) {
        return agentRepository.findByProjectIdOrderByCreatedAtDesc(projectId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private String getDefaultImage(AgentRole role) {
        // Imagem única; o papel é aplicado via variáveis de ambiente e políticas
        return "agentforge/agent:latest";
    }

    private AgentResponse toResponse(Agent agent) {
        return AgentResponse.builder()
                .id(agent.getId())
                .name(agent.getName())
                .role(agent.getRole())
                .status(agent.getStatus())
                .projectId(agent.getProjectId())
                .containerId(agent.getContainerId())
                .containerName(agent.getContainerName())
                .dockerImage(agent.getDockerImage())
                .workspacePath(agent.getWorkspacePath())
                .environment(agent.getEnvironment())
                .resources(deserializeResources(agent.getResourcesJson()))
                .permissions(deserializePermissions(agent.getPermissionsJson()))
                .opencodePort(agent.getOpencodePort())
                .lastHeartbeat(agent.getLastHeartbeat())
                .errorMessage(agent.getErrorMessage())
                .createdAt(agent.getCreatedAt())
                .updatedAt(agent.getUpdatedAt())
                .startedAt(agent.getStartedAt())
                .stoppedAt(agent.getStoppedAt())
                .build();
    }

    private Agent cloneAgent(Agent agent) {
        return Agent.builder()
                .id(agent.getId())
                .name(agent.getName())
                .role(agent.getRole())
                .status(agent.getStatus())
                .projectId(agent.getProjectId())
                .containerId(agent.getContainerId())
                .containerName(agent.getContainerName())
                .dockerImage(agent.getDockerImage())
                .workspacePath(agent.getWorkspacePath())
                .environment(agent.getEnvironment())
                .resourcesJson(agent.getResourcesJson())
                .permissionsJson(agent.getPermissionsJson())
                .opencodePort(agent.getOpencodePort())
                .lastHeartbeat(agent.getLastHeartbeat())
                .errorMessage(agent.getErrorMessage())
                .createdAt(agent.getCreatedAt())
                .updatedAt(agent.getUpdatedAt())
                .startedAt(agent.getStartedAt())
                .stoppedAt(agent.getStoppedAt())
                .build();
    }

    private String serialize(Object obj) {
        if (obj == null) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("Failed to serialize object", e);
            return "{}";
        }
    }

    private Map<String, Object> deserializeResources(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            return parsed != null ? parsed : Map.of();
        } catch (Exception e) {
            return Map.of();
        }
    }

    private AgentPermissions deserializePermissions(String json) {
        if (json == null || json.isBlank() || "null".equals(json)) {
            return AgentPermissions.builder().build();
        }
        try {
            AgentPermissions parsed = objectMapper.readValue(json, AgentPermissions.class);
            return parsed != null ? parsed : AgentPermissions.builder().build();
        } catch (Exception e) {
            return AgentPermissions.builder().build();
        }
    }
}