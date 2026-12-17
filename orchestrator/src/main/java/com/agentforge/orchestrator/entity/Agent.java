package com.agentforge.orchestrator.entity;

import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "agents", indexes = {
        @Index(name = "idx_agent_role", columnList = "role"),
        @Index(name = "idx_agent_status", columnList = "status"),
        @Index(name = "idx_agent_project", columnList = "project_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Agent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AgentStatus status = AgentStatus.STOPPED;

    @Column(name = "project_id")
    private UUID projectId;

    @Column(name = "container_id", length = 64)
    private String containerId;

    @Column(name = "container_name", length = 128)
    private String containerName;

    @Column(name = "docker_image", length = 255)
    private String dockerImage;

    @Column(name = "workspace_path", length = 512)
    private String workspacePath;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "agent_environment", joinColumns = @JoinColumn(name = "agent_id"))
    @MapKeyColumn(name = "env_key")
    @Column(name = "env_value", length = 1024)
    @Builder.Default
    private Map<String, String> environment = Map.of();

    @Column(name = "resources_json", columnDefinition = "text")
    private String resourcesJson; // CPU, memory limits

    @Column(name = "permissions_json", columnDefinition = "text")
    private String permissionsJson; // Serialized AgentPermissions

    @Column(name = "opencode_port")
    private Integer opencodePort;

    @Column(name = "last_heartbeat")
    private Instant lastHeartbeat;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "stopped_at")
    private Instant stoppedAt;
}