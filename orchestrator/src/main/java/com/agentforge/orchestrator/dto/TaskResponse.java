package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.TaskStatus;
import com.agentforge.orchestrator.model.TaskType;
import lombok.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponse {

    private UUID id;
    private String title;
    private String description;
    private TaskType type;
    private TaskStatus status;
    private UUID projectId;
    private UUID agentId;
    private UUID assignedBy;
    private UUID parentTaskId;
    private Map<String, Object> input;
    private Map<String, Object> output;
    private Map<String, Object> metadata;
    private Integer priority;
    private Integer retryCount;
    private Integer maxRetries;
    private String errorMessage;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant startedAt;
    private Instant completedAt;
    private Instant expiresAt;
}