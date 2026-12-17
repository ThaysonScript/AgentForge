package com.agentforge.orchestrator.entity;

import com.agentforge.orchestrator.model.TaskStatus;
import com.agentforge.orchestrator.model.TaskType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "tasks", indexes = {
        @Index(name = "idx_task_agent", columnList = "agent_id"),
        @Index(name = "idx_task_project", columnList = "project_id"),
        @Index(name = "idx_task_status", columnList = "status"),
        @Index(name = "idx_task_type", columnList = "type"),
        @Index(name = "idx_task_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TaskStatus status = TaskStatus.PENDING;

    @Column(name = "agent_id")
    private UUID agentId;

    @Column(name = "project_id")
    private UUID projectId;

    @Column(name = "assigned_by")
    private UUID assignedBy;

    @Column(name = "parent_task_id")
    private UUID parentTaskId;

    @Column(name = "input_json", columnDefinition = "text")
    private String inputJson; // Task input parameters

    @Column(name = "output_json", columnDefinition = "text")
    private String outputJson; // Task result

    @Column(name = "metadata_json", columnDefinition = "text")
    private String metadataJson; // Additional metadata

    @Column(name = "priority")
    @Builder.Default
    private int priority = 0;

    @Column(name = "retry_count")
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "max_retries")
    @Builder.Default
    private int maxRetries = 3;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;
}