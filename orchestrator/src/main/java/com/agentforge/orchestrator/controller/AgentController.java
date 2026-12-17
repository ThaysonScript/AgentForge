package com.agentforge.orchestrator.controller;

import com.agentforge.orchestrator.dto.AgentCreateRequest;
import com.agentforge.orchestrator.dto.AgentResponse;
import com.agentforge.orchestrator.dto.AgentUpdateRequest;
import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import com.agentforge.orchestrator.security.SecurityUtils;
import com.agentforge.orchestrator.service.AgentService;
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
@RequestMapping("/api/agents")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;
    private final SecurityUtils securityUtils;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<Page<AgentResponse>> getAllAgents(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) AgentRole role,
            @RequestParam(required = false) AgentStatus status,
            @PageableDefault(size = 20) Pageable pageable) {

        Page<AgentResponse> agents = agentService.getAllAgents(projectId, role, status, pageable);
        return ResponseEntity.ok(agents);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> getAgent(@PathVariable UUID id) {
        AgentResponse agent = agentService.getAgentById(id);
        return ResponseEntity.ok(agent);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> createAgent(
            @Valid @RequestBody AgentCreateRequest request,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        AgentResponse agent = agentService.createAgent(request, userId);
        return ResponseEntity.status(201).body(agent);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> updateAgent(
            @PathVariable UUID id,
            @Valid @RequestBody AgentUpdateRequest request,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        AgentResponse agent = agentService.updateAgent(id, request, userId);
        return ResponseEntity.ok(agent);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteAgent(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        agentService.deleteAgent(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> startAgent(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        AgentResponse agent = agentService.startAgent(id, userId);
        return ResponseEntity.ok(agent);
    }

    @PostMapping("/{id}/stop")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> stopAgent(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        AgentResponse agent = agentService.stopAgent(id, userId);
        return ResponseEntity.ok(agent);
    }

    @PostMapping("/{id}/restart")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AgentResponse> restartAgent(
            @PathVariable UUID id,
            Authentication authentication) {

        UUID userId = getUserId(authentication);
        AgentResponse agent = agentService.restartAgent(id, userId);
        return ResponseEntity.ok(agent);
    }

    @GetMapping("/project/{projectId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<java.util.List<AgentResponse>> getAgentsByProject(@PathVariable UUID projectId) {
        return ResponseEntity.ok(agentService.getAgentsForProject(projectId));
    }

    private UUID getUserId(Authentication authentication) {
        return securityUtils.getCurrentUserId(authentication);
    }
}