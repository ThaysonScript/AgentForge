package com.agentforge.orchestrator.controller;

import com.agentforge.orchestrator.dto.TaskCreateRequest;
import com.agentforge.orchestrator.dto.TaskResponse;
import com.agentforge.orchestrator.dto.TaskUpdateRequest;
import com.agentforge.orchestrator.model.TaskStatus;
import com.agentforge.orchestrator.model.TaskType;
import com.agentforge.orchestrator.security.SecurityUtils;
import com.agentforge.orchestrator.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;
    private final SecurityUtils securityUtils;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<Page<TaskResponse>> getAllTasks(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID agentId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskType type,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<TaskResponse> tasks = taskService.getAllTasks(projectId, agentId, status, type, pageable);
        return ResponseEntity.ok(tasks);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID id) {
        TaskResponse task = taskService.getTaskById(id);
        return ResponseEntity.ok(task);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<TaskResponse> createTask(
            @Valid @RequestBody TaskCreateRequest request,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        TaskResponse task = taskService.createTask(request, userId);
        return ResponseEntity.status(201).body(task);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable UUID id,
            @Valid @RequestBody TaskUpdateRequest request,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        TaskResponse task = taskService.updateTask(id, request, userId);
        return ResponseEntity.ok(task);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<Void> cancelTask(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        taskService.cancelTask(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<TaskResponse> approveTask(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        TaskResponse task = taskService.approveTask(id, userId);
        return ResponseEntity.ok(task);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<TaskResponse> rejectTask(
            @PathVariable UUID id,
            @RequestParam String reason,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        TaskResponse task = taskService.rejectTask(id, reason, userId);
        return ResponseEntity.ok(task);
    }

    private UUID getUserId(Authentication authentication) {
        return securityUtils.getCurrentUserId(authentication);
    }
}