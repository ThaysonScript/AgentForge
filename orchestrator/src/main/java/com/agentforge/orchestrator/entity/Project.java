package com.agentforge.orchestrator.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "projects", indexes = {
        @Index(name = "idx_project_owner", columnList = "owner_id"),
        @Index(name = "idx_project_git_url", columnList = "git_url")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "git_url", length = 500)
    private String gitUrl;

    @Column(name = "git_branch", length = 100)
    @Builder.Default
    private String gitBranch = "main";

    @Column(name = "git_credentials_id")
    private UUID gitCredentialsId;

    @Column(name = "workspace_path", length = 512)
    private String workspacePath;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "default_agent_role")
    @Enumerated(EnumType.STRING)
    private com.agentforge.orchestrator.model.AgentRole defaultAgentRole;

    @Column(name = "settings_json", columnDefinition = "text")
    private String settingsJson; // Build commands, test commands, etc.

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "last_accessed_at")
    private Instant lastAccessedAt;

    @Column(name = "is_active")
    @Builder.Default
    private boolean active = true;
}