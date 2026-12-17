package com.agentforge.orchestrator.dto;

import com.agentforge.orchestrator.model.TaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskCreateRequest {

    @NotBlank
    private String title;

    private String description;

    @NotNull
    private TaskType type;

    @NotNull
    private UUID projectId;

    private UUID agentId;

    private Map<String, Object> input;

    private Map<String, Object> metadata;

    private Integer priority;

    private Integer maxRetries;
}