package com.agentforge.orchestrator.controller;

import com.agentforge.orchestrator.dto.ProjectCreateRequest;
import com.agentforge.orchestrator.dto.ProjectResponse;
import com.agentforge.orchestrator.entity.Project;
import com.agentforge.orchestrator.repository.ProjectRepository;
import com.agentforge.orchestrator.security.SecurityUtils;
import com.agentforge.orchestrator.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectRepository projectRepository;
    private final AuditService auditService;
    private final SecurityUtils securityUtils;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<Page<ProjectResponse>> getAllProjects(
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication) {

        UUID userId = securityUtils.getCurrentUserId(authentication);
        Page<Project> projects = projectRepository.findByOwnerId(userId, pageable);
        return ResponseEntity.ok(projects.map(this::toResponse));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<ProjectResponse> getProject(@PathVariable UUID id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + id));
        return ResponseEntity.ok(toResponse(project));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    @Transactional
    public ResponseEntity<ProjectResponse> createProject(
            @Valid @RequestBody ProjectCreateRequest request,
            Authentication authentication) {

        UUID userId = securityUtils.getCurrentUserId(authentication);

        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .gitUrl(request.getGitUrl())
                .gitBranch(request.getGitBranch() != null ? request.getGitBranch() : "main")
                .gitCredentialsId(request.getGitCredentialsId())
                .workspacePath(request.getWorkspacePath())
                .ownerId(userId)
                .defaultAgentRole(request.getDefaultAgentRole())
                .settingsJson(serialize(request.getSettings()))
                .active(true)
                .build();

        project = projectRepository.save(project);

        auditService.logSimple(
                com.agentforge.orchestrator.model.AuditAction.PROJECT_CREATE,
                "Project", project.getId().toString(), project.getName(), userId
        );

        return ResponseEntity.status(201).body(toResponse(project));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    @Transactional
    public ResponseEntity<ProjectResponse> updateProject(
            @PathVariable UUID id,
            @Valid @RequestBody ProjectCreateRequest request,
            Authentication authentication) {

        UUID userId = securityUtils.getCurrentUserId(authentication);

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + id));

        if (!project.getOwnerId().equals(userId)) {
            return ResponseEntity.status(403).build();
        }

        project.setName(request.getName());
        project.setDescription(request.getDescription());
        project.setGitUrl(request.getGitUrl());
        project.setGitBranch(request.getGitBranch());
        project.setGitCredentialsId(request.getGitCredentialsId());
        project.setWorkspacePath(request.getWorkspacePath());
        project.setDefaultAgentRole(request.getDefaultAgentRole());
        project.setSettingsJson(serialize(request.getSettings()));

        project = projectRepository.save(project);

        auditService.logSimple(
                com.agentforge.orchestrator.model.AuditAction.PROJECT_UPDATE,
                "Project", project.getId().toString(), project.getName(), userId
        );

        return ResponseEntity.ok(toResponse(project));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<Void> deleteProject(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = securityUtils.getCurrentUserId(authentication);

        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Project not found: " + id));

        if (!project.getOwnerId().equals(userId)) {
            return ResponseEntity.status(403).build();
        }

        project.setActive(false);
        projectRepository.save(project);

        auditService.logSimple(
                com.agentforge.orchestrator.model.AuditAction.PROJECT_DELETE,
                "Project", project.getId().toString(), project.getName(), userId
        );

        return ResponseEntity.noContent().build();
    }

    private ProjectResponse toResponse(Project project) {
        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .gitUrl(project.getGitUrl())
                .gitBranch(project.getGitBranch())
                .gitCredentialsId(project.getGitCredentialsId())
                .workspacePath(project.getWorkspacePath())
                .ownerId(project.getOwnerId())
                .defaultAgentRole(project.getDefaultAgentRole())
                .settings(deserializeSettings(project.getSettingsJson()))
                .active(project.isActive())
                .createdAt(project.getCreatedAt())
                .updatedAt(project.getUpdatedAt())
                .lastAccessedAt(project.getLastAccessedAt())
                .build();
    }

    private String serialize(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private java.util.Map<String, Object> deserializeSettings(String json) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, java.util.Map.class);
        } catch (Exception e) {
            return java.util.Map.of();
        }
    }
}