package com.agentforge.orchestrator.dto;

import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskUpdateRequest {

    private String title;

    private String description;

    private Integer priority;

    private Map<String, Object> metadata;
}