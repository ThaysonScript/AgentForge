package com.agentforge.orchestrator.controller;

import com.agentforge.orchestrator.entity.AuditLog;
import com.agentforge.orchestrator.model.AuditAction;
import com.agentforge.orchestrator.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditLogRepository auditLogRepository;

    @GetMapping
    public ResponseEntity<Page<AuditLog>> getAuditLogs(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) UUID agentId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String resourceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant end,
            @PageableDefault(size = 50) Pageable pageable) {

        if (userId != null) {
            if (start != null) {
                return ResponseEntity.ok(auditLogRepository.findByUserIdAndTimestampAfter(userId, start, pageable));
            }
            return ResponseEntity.ok(auditLogRepository.findByUserId(userId, pageable));
        }

        if (agentId != null) {
            return ResponseEntity.ok(auditLogRepository.findByAgentId(agentId, pageable));
        }

        if (action != null) {
            return ResponseEntity.ok(auditLogRepository.findByAction(action, pageable));
        }

        if (resourceType != null && resourceId != null) {
            return ResponseEntity.ok(auditLogRepository.findByResourceTypeAndResourceId(resourceType, resourceId, pageable));
        }

        if (start != null && end != null) {
            return ResponseEntity.ok(auditLogRepository.findByTimestampBetween(start, end, pageable));
        }

        return ResponseEntity.ok(auditLogRepository.findAll(pageable));
    }

    @GetMapping("/recent")
    public ResponseEntity<java.util.List<AuditLog>> getRecentLogs() {
        return ResponseEntity.ok(auditLogRepository.findTop100ByOrderByTimestampDesc());
    }

    @GetMapping("/stats")
    public ResponseEntity<AuditStats> getStats() {
        Instant dayAgo = Instant.now().minusSeconds(86400);
        long failedCount = auditLogRepository.countFailedActionsSince(dayAgo);
        long totalCount = auditLogRepository.countByTimestampAfter(dayAgo);

        return ResponseEntity.ok(new AuditStats(totalCount, failedCount));
    }

    public record AuditStats(long totalLast24h, long failedLast24h) {}
}