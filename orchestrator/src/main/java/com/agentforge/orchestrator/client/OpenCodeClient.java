package com.agentforge.orchestrator.client;

import com.agentforge.orchestrator.entity.Agent;
import com.agentforge.orchestrator.repository.AgentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OpenCodeClient {

    private final WebClient.Builder webClientBuilder;
    private final AgentRepository agentRepository;

    @Value("${OPENCODE_TIMEOUT_SECONDS:300}")
    private int timeoutSeconds;

    private WebClient clientFor(UUID agentId) {
        String host = agentRepository.findById(agentId)
                .map(Agent::getContainerName)
                .filter(name -> name != null && !name.isBlank())
                .orElse("agentforge-agent-" + agentId.toString().substring(0, 8));
        return webClientBuilder
                .baseUrl("http://" + host + ":4096")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public void executeTask(UUID agentId, UUID taskId, String taskType, String inputJson) {
        Map<String, Object> payload = Map.of(
                "taskId", taskId.toString(),
                "type", taskType,
                "input", inputJson == null ? "{}" : inputJson
        );

        clientFor(agentId).post()
                .uri("/api/v1/tasks/execute")
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .onErrorResume(e -> {
                    log.error("Failed to execute task {} on agent {}: {}", taskId, agentId, e.getMessage());
                    return Mono.empty();
                })
                .subscribe();
    }

    public void cancelTask(UUID agentId, UUID taskId) {
        clientFor(agentId).post()
                .uri("/api/v1/tasks/" + taskId + "/cancel")
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(30))
                .onErrorResume(e -> {
                    log.warn("Failed to cancel task {} on agent {}: {}", taskId, agentId, e.getMessage());
                    return Mono.empty();
                })
                .subscribe();
    }

    public void resumeTask(UUID agentId, UUID taskId) {
        clientFor(agentId).post()
                .uri("/api/v1/tasks/" + taskId + "/resume")
                .retrieve()
                .bodyToMono(Void.class)
                .timeout(Duration.ofSeconds(30))
                .onErrorResume(e -> {
                    log.warn("Failed to resume task {} on agent {}: {}", taskId, agentId, e.getMessage());
                    return Mono.empty();
                })
                .subscribe();
    }

    public Mono<AgentHealthResponse> checkHealth(UUID agentId) {
        return clientFor(agentId).get()
                .uri("/health")
                .retrieve()
                .bodyToMono(AgentHealthResponse.class)
                .timeout(Duration.ofSeconds(10))
                .onErrorReturn(new AgentHealthResponse(false, "Unreachable"));
    }

    public record AgentHealthResponse(boolean healthy, String status) {}
}