package com.agentforge.orchestrator.service;

import com.agentforge.orchestrator.entity.AuditLog;
import com.agentforge.orchestrator.model.AuditAction;
import com.agentforge.orchestrator.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Async
    public CompletableFuture<Void> log(AuditAction action,
                                        String resourceType,
                                        String resourceId,
                                        String resourceName,
                                        Object before,
                                        Object after,
                                        UUID userId,
                                        UUID agentId,
                                        boolean success,
                                        String errorMessage) {

        try {
            String ipAddress = null;
            String userAgent = null;

            // Tentar obter request atual para IP/User-Agent
            // (em contexto async pode não estar disponível)

            AuditLog logEntry = AuditLog.builder()
                    .userId(userId)
                    .agentId(agentId)
                    .action(action)
                    .resourceType(resourceType)
                    .resourceId(resourceId)
                    .resourceName(resourceName)
                    .beforeJson(serialize(before))
                    .afterJson(serialize(after))
                    .ipAddress(ipAddress)
                    .userAgent(userAgent)
                    .success(success)
                    .errorMessage(errorMessage)
                    .timestamp(Instant.now())
                    .build();

            auditLogRepository.save(logEntry);

        } catch (Exception e) {
            log.error("Failed to write audit log", e);
        }

        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> logSimple(AuditAction action,
                                              String resourceType,
                                              String resourceId,
                                              String resourceName,
                                              UUID userId) {
        return log(action, resourceType, resourceId, resourceName, null, null, userId, null, true, null);
    }

    private String serialize(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return obj.toString();
        }
    }
}