package com.agentforge.orchestrator.service;

import com.agentforge.orchestrator.dto.TaskCreateRequest;
import com.agentforge.orchestrator.dto.TaskResponse;
import com.agentforge.orchestrator.dto.TaskUpdateRequest;
import com.agentforge.orchestrator.entity.Agent;
import com.agentforge.orchestrator.entity.Project;
import com.agentforge.orchestrator.entity.Task;
import com.agentforge.orchestrator.exception.ResourceNotFoundException;
import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import com.agentforge.orchestrator.model.AuditAction;
import com.agentforge.orchestrator.model.TaskStatus;
import com.agentforge.orchestrator.model.TaskType;
import com.agentforge.orchestrator.client.OpenCodeClient;
import com.agentforge.orchestrator.repository.AgentRepository;
import com.agentforge.orchestrator.repository.ProjectRepository;
import com.agentforge.orchestrator.repository.TaskRepository;
import com.agentforge.orchestrator.util.Tx;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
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
public class TaskService {

    private final TaskRepository taskRepository;
    private final AgentRepository agentRepository;
    private final ProjectRepository projectRepository;
    private final AgentService agentService;
    private final AuditService auditService;
    private final OpenCodeClient openCodeClient;
    private final ObjectMapper objectMapper;

    public Page<TaskResponse> getAllTasks(UUID projectId, UUID agentId, TaskStatus status, TaskType type, Pageable pageable) {
        if (projectId != null && agentId != null) {
            return taskRepository.findByProjectIdAndAgentId(projectId, agentId, pageable).map(this::toResponse);
        } else if (projectId != null) {
            return taskRepository.findByProjectId(projectId, pageable).map(this::toResponse);
        } else if (agentId != null) {
            return taskRepository.findByAgentId(agentId, pageable).map(this::toResponse);
        } else if (status != null) {
            return taskRepository.findByStatus(status, pageable).map(this::toResponse);
        }
        return taskRepository.findAll(pageable).map(this::toResponse);
    }

    public TaskResponse getTaskById(UUID id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));
        return toResponse(task);
    }

    public TaskResponse createTask(TaskCreateRequest request, UUID userId) {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + request.getProjectId()));

        Task task = Task.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .type(request.getType())
                .projectId(request.getProjectId())
                .assignedBy(userId)
                .inputJson(serialize(request.getInput()))
                .metadataJson(serialize(request.getMetadata()))
                .priority(request.getPriority() != null ? request.getPriority() : 0)
                .maxRetries(request.getMaxRetries() != null ? request.getMaxRetries() : 3)
                .status(TaskStatus.PENDING)
                .build();

        // Auto-assign to agent if specified
        if (request.getAgentId() != null) {
            Agent agent = agentRepository.findById(request.getAgentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Agent not found: " + request.getAgentId()));
            if (agent.getStatus() != AgentStatus.RUNNING) {
                throw new IllegalStateException("Agent is not running: " + agent.getStatus());
            }
            task.setAgentId(agent.getId());
            task.setStatus(TaskStatus.ASSIGNED);
        }

        task = taskRepository.save(task);

        auditService.log(AuditAction.TASK_CREATE, "Task", task.getId().toString(), task.getTitle(),
                null, task, userId, null, true, null);

        // Se não foi atribuído, o scheduler vai pegar
        if (task.getAgentId() != null) {
            final UUID taskId = task.getId();
            Tx.afterCommit(() -> dispatchTaskAsync(taskId));
        }

        return toResponse(task);
    }

    public TaskResponse updateTask(UUID id, TaskUpdateRequest request, UUID userId) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));

        Task oldTask = cloneTask(task);

        if (request.getTitle() != null) {
            task.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getMetadata() != null) {
            task.setMetadataJson(serialize(request.getMetadata()));
        }

        task = taskRepository.save(task);

        auditService.log(AuditAction.TASK_UPDATE, "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, userId, null, true, null);

        return toResponse(task);
    }

    public void cancelTask(UUID id, UUID userId) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));

        if (task.getStatus().isTerminal()) {
            throw new IllegalStateException("Cannot cancel task in terminal state: " + task.getStatus());
        }

        Task oldTask = cloneTask(task);
        task.setStatus(TaskStatus.CANCELLED);
        task.setCompletedAt(Instant.now());
        taskRepository.save(task);

        // Notificar agente se estiver rodando
        if (task.getAgentId() != null) {
            openCodeClient.cancelTask(task.getAgentId(), task.getId());
        }

        auditService.log(AuditAction.TASK_CANCEL, "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, userId, null, true, null);
    }

    public TaskResponse approveTask(UUID id, UUID userId) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));

        if (task.getStatus() != TaskStatus.WAITING_APPROVAL) {
            throw new IllegalStateException("Task is not waiting for approval");
        }

        Task oldTask = cloneTask(task);
        task.setStatus(TaskStatus.RUNNING);
        taskRepository.save(task);

        // Continuar execução no agente
        if (task.getAgentId() != null) {
            openCodeClient.resumeTask(task.getAgentId(), task.getId());
        }

        auditService.log(AuditAction.TASK_APPROVE, "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, userId, null, true, null);

        return toResponse(task);
    }

    public TaskResponse rejectTask(UUID id, String reason, UUID userId) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));

        if (task.getStatus() != TaskStatus.WAITING_APPROVAL) {
            throw new IllegalStateException("Task is not waiting for approval");
        }

        Task oldTask = cloneTask(task);
        task.setStatus(TaskStatus.FAILED);
        task.setErrorMessage("Rejected: " + reason);
        task.setCompletedAt(Instant.now());
        taskRepository.save(task);

        auditService.log(AuditAction.TASK_REJECT, "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, userId, null, true, null);

        return toResponse(task);
    }

    @Scheduled(fixedDelay = 5000) // Every 5 seconds
    @Transactional
    public void dispatchPendingTasks() {
        List<Task> pendingTasks = taskRepository.findUnassignedPendingTasks(TaskStatus.PENDING);

        for (Task task : pendingTasks) {
            try {
                assignTaskToAgent(task);
            } catch (Exception e) {
                log.error("Failed to assign task {}", task.getId(), e);
            }
        }
    }

    private void assignTaskToAgent(Task task) {
        // Encontrar agente disponível com role compatível
        AgentRole requiredRole = task.getType().getDefaultRole();

        List<Agent> availableAgents = agentRepository.findByRoleAndStatusIn(
                requiredRole,
                List.of(AgentStatus.RUNNING)
        );

        if (availableAgents.isEmpty()) {
            // Fallback: qualquer agente RUNNING
            availableAgents = agentRepository.findByStatusIn(List.of(AgentStatus.RUNNING));
        }

        if (availableAgents.isEmpty()) {
            log.debug("No available agents for task {}", task.getId());
            return;
        }

        // Escolher agente com menos tarefas ativas
        Agent bestAgent = availableAgents.stream()
                .min((a1, a2) -> {
                    long c1 = taskRepository.countByAgentIdAndStatus(a1.getId(), TaskStatus.RUNNING);
                    long c2 = taskRepository.countByAgentIdAndStatus(a2.getId(), TaskStatus.RUNNING);
                    return Long.compare(c1, c2);
                })
                .orElse(availableAgents.get(0));

        task.setAgentId(bestAgent.getId());
        task.setStatus(TaskStatus.ASSIGNED);
        taskRepository.save(task);

        final UUID taskId = task.getId();
        Tx.afterCommit(() -> dispatchTaskAsync(taskId));
    }

    public void dispatchTaskAsync(UUID taskId) {
        try {
            Task task = taskRepository.findById(taskId).orElse(null);
            if (task == null || task.getAgentId() == null) {
                return;
            }

            task.setStatus(TaskStatus.RUNNING);
            task.setStartedAt(Instant.now());
            taskRepository.save(task);

            auditService.log(AuditAction.TASK_START, "Task", task.getId().toString(), task.getTitle(),
                    null, task, task.getAssignedBy(), null, true, null);

            // Enviar para OpenCode
            openCodeClient.executeTask(task.getAgentId(), task.getId(), task.getType().name(), task.getInputJson());

        } catch (Exception e) {
            log.error("Failed to dispatch task {}", taskId, e);
            handleTaskError(taskId, "Dispatch failed: " + e.getMessage());
        }
    }

    public void handleTaskCompletion(UUID taskId, String output, boolean success) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) return;

        Task oldTask = cloneTask(task);

        if (success) {
            task.setStatus(TaskStatus.COMPLETED);
            task.setOutputJson(output);
        } else {
            task.setStatus(TaskStatus.FAILED);
            task.setErrorMessage(output);
        }

        task.setCompletedAt(Instant.now());
        task.setRetryCount(task.getRetryCount() + (success ? 0 : 1));
        taskRepository.save(task);

        auditService.log(
                success ? AuditAction.TASK_COMPLETE : AuditAction.TASK_FAIL,
                "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, task.getAssignedBy(), null, true, null
        );
    }

    public void handleTaskApprovalRequest(UUID taskId, String details) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) return;

        Task oldTask = cloneTask(task);
        task.setStatus(TaskStatus.WAITING_APPROVAL);
        task.setMetadataJson(updateMetadataWithApproval(task.getMetadataJson(), details));
        taskRepository.save(task);

        auditService.log(AuditAction.TASK_APPROVAL_REQUESTED, "Task", task.getId().toString(), task.getTitle(),
                oldTask, task, task.getAssignedBy(), null, true, null);
    }

    private void handleTaskError(UUID taskId, String errorMessage) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) return;

        if (task.getRetryCount() < task.getMaxRetries()) {
            task.setStatus(TaskStatus.RETRYING);
            task.setErrorMessage(errorMessage);
            taskRepository.save(task);

            // Re-dispatch after delay
            dispatchTaskAsync(taskId);
        } else {
            task.setStatus(TaskStatus.FAILED);
            task.setErrorMessage(errorMessage);
            task.setCompletedAt(Instant.now());
            taskRepository.save(task);
        }
    }

    @Scheduled(fixedDelay = 60000) // Every minute
    @Transactional
    public void checkExpiredTasks() {
        List<Task> expiredTasks = taskRepository.findExpiredTasks(
                Instant.now(),
                List.of(TaskStatus.COMPLETED, TaskStatus.FAILED, TaskStatus.CANCELLED, TaskStatus.TIMED_OUT)
        );

        for (Task task : expiredTasks) {
            Task oldTask = cloneTask(task);
            task.setStatus(TaskStatus.TIMED_OUT);
            task.setErrorMessage("Task timed out");
            task.setCompletedAt(Instant.now());
            taskRepository.save(task);

            auditService.log(AuditAction.TASK_TIMEOUT, "Task", task.getId().toString(), task.getTitle(),
                    oldTask, task, task.getAssignedBy(), null, true, null);
        }
    }

    private TaskResponse toResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .type(task.getType())
                .status(task.getStatus())
                .projectId(task.getProjectId())
                .agentId(task.getAgentId())
                .assignedBy(task.getAssignedBy())
                .parentTaskId(task.getParentTaskId())
                .input(deserializeInput(task.getInputJson()))
                .output(deserializeOutput(task.getOutputJson()))
                .metadata(deserializeMetadata(task.getMetadataJson()))
                .priority(task.getPriority())
                .retryCount(task.getRetryCount())
                .maxRetries(task.getMaxRetries())
                .errorMessage(task.getErrorMessage())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .startedAt(task.getStartedAt())
                .completedAt(task.getCompletedAt())
                .expiresAt(task.getExpiresAt())
                .build();
    }

    private Task cloneTask(Task task) {
        return Task.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .type(task.getType())
                .status(task.getStatus())
                .projectId(task.getProjectId())
                .agentId(task.getAgentId())
                .assignedBy(task.getAssignedBy())
                .parentTaskId(task.getParentTaskId())
                .inputJson(task.getInputJson())
                .outputJson(task.getOutputJson())
                .metadataJson(task.getMetadataJson())
                .priority(task.getPriority())
                .retryCount(task.getRetryCount())
                .maxRetries(task.getMaxRetries())
                .errorMessage(task.getErrorMessage())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .startedAt(task.getStartedAt())
                .completedAt(task.getCompletedAt())
                .expiresAt(task.getExpiresAt())
                .build();
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> deserializeInput(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Map<String, Object> deserializeOutput(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Map<String, Object> deserializeMetadata(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String updateMetadataWithApproval(String metadataJson, String approvalDetails) {
        try {
            Map<String, Object> metadata = objectMapper.readValue(metadataJson, Map.class);
            metadata.put("approvalDetails", approvalDetails);
            metadata.put("approvalRequestedAt", Instant.now().toString());
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception e) {
            return "{\"approvalDetails\":\"" + approvalDetails + "\"}";
        }
    }
}