package com.agentforge.orchestrator.service;

import com.agentforge.orchestrator.entity.Agent;
import com.agentforge.orchestrator.model.AgentStatus;
import com.agentforge.orchestrator.repository.AgentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.CreateContainerResponse;
import com.github.dockerjava.api.command.InspectContainerResponse;
import com.github.dockerjava.api.model.AccessMode;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Container;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.Volume;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class DockerAgentService {

    private final DockerClient dockerClient;
    private final AgentRepository agentRepository;
    private final ObjectMapper objectMapper;

    @Value("${AGENTS_NETWORK:agents_net}")
    private String agentsNetwork;

    @Value("${EGRESS_GATEWAY_HOST:egress-gateway}")
    private String egressGatewayHost;

    @Value("${HOST_WORKSPACES_DIR:}")
    private String hostWorkspacesDir;

    @Value("${ORCHESTRATOR_CALLBACK_URL:http://agentforge-api:8080/api/callbacks/tasks}")
    private String orchestratorCallbackUrl;

    @Async
    public CompletableFuture<Void> createContainerAsync(UUID agentId) {
        try {
            Agent agent = agentRepository.findById(agentId)
                    .orElseThrow(() -> new IllegalStateException("Agent not found: " + agentId));

            log.info("Creating container for agent: {} ({})", agent.getName(), agentId);

            ensureWorkspaceDirectory(agent);

            String containerName = containerNameFor(agent);
            HostConfig hostConfig = createHostConfig(agent);
            Map<String, String> env = buildEnvironment(agent);

            CreateContainerCmd cmd = dockerClient.createContainerCmd(agent.getDockerImage())
                    .withName(containerName)
                    .withHostConfig(hostConfig)
                    .withWorkingDir("/workspace")
                    .withEntrypoint("/entrypoint.sh")
                    .withCmd(new String[0])
                    .withExposedPorts(ExposedPort.tcp(4096))
                    .withEnv(env.entrySet().stream()
                            .map(e -> e.getKey() + "=" + e.getValue())
                            .toArray(String[]::new))
                    .withLabels(Map.of(
                            "agentforge.agent.id", agentId.toString(),
                            "agentforge.agent.name", agent.getName(),
                            "agentforge.agent.role", agent.getRole().name(),
                            "agentforge.managed", "true"
                    ));

            CreateContainerResponse response = cmd.exec();
            String containerId = response.getId();
            log.info("Container created: {} ({}) for agent {}", containerId, containerName, agentId);

            dockerClient.startContainerCmd(containerId).exec();

            agent.setContainerId(containerId);
            agent.setContainerName(containerName);
            agent.setStatus(AgentStatus.STARTING);
            agent.setStartedAt(Instant.now());
            agentRepository.save(agent);

            waitForReady(containerId, agentId);

        } catch (Exception e) {
            log.error("Failed to create container for agent {}", agentId, e);
            handleAgentError(agentId, "Container creation failed: " + e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> startContainerAsync(UUID agentId) {
        try {
            Agent agent = agentRepository.findById(agentId)
                    .orElseThrow(() -> new IllegalStateException("Agent not found: " + agentId));

            if (agent.getContainerId() == null) {
                throw new IllegalStateException("Agent has no container");
            }

            dockerClient.startContainerCmd(agent.getContainerId()).exec();

            agent.setStatus(AgentStatus.STARTING);
            agent.setStartedAt(Instant.now());
            agentRepository.save(agent);

            waitForReady(agent.getContainerId(), agentId);

        } catch (Exception e) {
            log.error("Failed to start container for agent {}", agentId, e);
            handleAgentError(agentId, "Container start failed: " + e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> stopContainerAsync(UUID agentId) {
        try {
            Agent agent = agentRepository.findById(agentId)
                    .orElseThrow(() -> new IllegalStateException("Agent not found: " + agentId));

            if (agent.getContainerId() != null) {
                dockerClient.stopContainerCmd(agent.getContainerId())
                        .withTimeout(15)
                        .exec();
            }

            agent.setStatus(AgentStatus.STOPPED);
            agent.setStoppedAt(Instant.now());
            agentRepository.save(agent);

        } catch (Exception e) {
            log.error("Failed to stop container for agent {}", agentId, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> restartContainerAsync(UUID agentId) {
        try {
            Agent agent = agentRepository.findById(agentId)
                    .orElseThrow(() -> new IllegalStateException("Agent not found: " + agentId));

            if (agent.getContainerId() != null) {
                dockerClient.restartContainerCmd(agent.getContainerId())
                        .withTimeout(15)
                        .exec();
            }

            agent.setStatus(AgentStatus.RESTARTING);
            agentRepository.save(agent);

            waitForReady(agent.getContainerId(), agentId);

        } catch (Exception e) {
            log.error("Failed to restart container for agent {}", agentId, e);
            handleAgentError(agentId, "Container restart failed: " + e.getMessage());
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> deleteContainerAsync(UUID agentId) {
        try {
            Agent agent = agentRepository.findById(agentId).orElse(null);
            if (agent != null && agent.getContainerId() != null) {
                removeContainer(agent.getContainerId());
            }
        } catch (Exception e) {
            log.error("Failed to delete container for agent {}", agentId, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async
    public CompletableFuture<Void> deleteContainerByIdAsync(String containerId) {
        if (containerId == null || containerId.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        try {
            removeContainer(containerId);
        } catch (Exception e) {
            log.error("Failed to delete container {}", containerId, e);
        }
        return CompletableFuture.completedFuture(null);
    }

    private void removeContainer(String containerId) {
        try {
            dockerClient.stopContainerCmd(containerId).withTimeout(10).exec();
        } catch (Exception ignored) {
            log.debug("Stop before remove failed (already stopped?): {}", ignored.getMessage());
        }
        dockerClient.removeContainerCmd(containerId)
                .withForce(true)
                .withRemoveVolumes(true)
                .exec();
    }

    public InspectContainerResponse inspectContainer(String containerId) {
        return dockerClient.inspectContainerCmd(containerId).exec();
    }

    public List<Container> listAgentContainers() {
        return dockerClient.listContainersCmd()
                .withShowAll(true)
                .withLabelFilter(Map.of("agentforge.managed", "true"))
                .exec();
    }

    private String containerNameFor(Agent agent) {
        String safeName = agent.getName().toLowerCase().replaceAll("[^a-z0-9_.-]", "-");
        return "agentforge-agent-" + safeName + "-" + agent.getId().toString().substring(0, 8);
    }

    private Map<String, String> buildEnvironment(Agent agent) {
        Map<String, String> env = new HashMap<>(agent.getEnvironment());

        env.put("AGENT_ID", agent.getId().toString());
        env.put("AGENT_NAME", agent.getName());
        env.put("AGENT_ROLE", agent.getRole().name());
        env.put("AGENT_LISTEN_PORT", "4096");
        env.put("WORKSPACE_PATH", "/workspace");
        env.put("AGENT_PERMISSIONS", agent.getPermissionsJson() != null ? agent.getPermissionsJson() : "{}");
        env.put("ORCHESTRATOR_CALLBACK_URL", orchestratorCallbackUrl);
        env.put("EGRESS_GATEWAY", egressGatewayHost);

        return env;
    }

    private HostConfig createHostConfig(Agent agent) {
        Map<String, Object> resources = parseResources(agent.getResourcesJson());

        HostConfig hostConfig = HostConfig.newHostConfig()
                .withNetworkMode(agentsNetwork)
                .withAutoRemove(false)
                .withPrivileged(false)
                .withReadonlyRootfs(false)
                .withInit(true)
                .withSecurityOpts(List.of("no-new-privileges:true"));

        if (resources.containsKey("cpu")) {
            double cpu = ((Number) resources.get("cpu")).doubleValue();
            hostConfig.withCpuQuota((long) (cpu * 100000))
                    .withCpuPeriod(100000L);
        }

        if (resources.containsKey("memory")) {
            long memoryBytes = parseMemory(resources.get("memory").toString());
            hostConfig.withMemory(memoryBytes)
                    .withMemorySwap(memoryBytes * 2);
        }

        List<Bind> binds = new ArrayList<>();

        String hostWorkspace = resolveHostWorkspace(agent);
        if (hostWorkspace != null) {
            boolean readOnly = !canWriteWorkspace(agent);
            Volume volume = new Volume("/workspace");
            binds.add(readOnly
                    ? new Bind(hostWorkspace, volume, AccessMode.ro)
                    : new Bind(hostWorkspace, volume, AccessMode.rw));
        }

        hostConfig.withBinds(binds.toArray(new Bind[0]));
        return hostConfig;
    }

    private void waitForReady(String containerId, UUID agentId) {
        int attempts = 0;
        while (attempts < 30) {
            try {
                Thread.sleep(1000);
                attempts++;

                InspectContainerResponse inspect = dockerClient.inspectContainerCmd(containerId).exec();
                Boolean running = inspect.getState() != null ? inspect.getState().getRunning() : null;
                if (running == null || !running) {
                    throw new IllegalStateException("Container stopped unexpectedly");
                }

                if (attempts >= 4) {
                    Agent agent = agentRepository.findById(agentId).orElse(null);
                    if (agent != null) {
                        agent.setStatus(AgentStatus.RUNNING);
                        agent.setOpencodePort(4096);
                        agent.setLastHeartbeat(Instant.now());
                        agent.setErrorMessage(null);
                        agentRepository.save(agent);
                    }
                    log.info("Agent {} is running", agentId);
                    return;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.debug("Waiting for agent {} to become ready: {}", agentId, e.getMessage());
            }
        }

        handleAgentError(agentId, "Agent did not become ready in time");
    }

    private void handleAgentError(UUID agentId, String errorMessage) {
        Agent agent = agentRepository.findById(agentId).orElse(null);
        if (agent != null) {
            agent.setStatus(AgentStatus.ERROR);
            agent.setErrorMessage(errorMessage);
            agentRepository.save(agent);
        }
    }

    private void ensureWorkspaceDirectory(Agent agent) {
        String path = agent.getWorkspacePath();
        if (path == null || !path.startsWith("/workspace")) {
            return;
        }
        try {
            Files.createDirectories(Paths.get(path));
            try {
                Files.setPosixFilePermissions(Paths.get(path),
                        java.nio.file.attribute.PosixFilePermissions.fromString("rwxrwxrwx"));
            } catch (Exception ignored) {
                // non-POSIX filesystem
            }
        } catch (Exception e) {
            log.warn("Could not create workspace dir {}: {}", path, e.getMessage());
        }
    }

    private String resolveHostWorkspace(Agent agent) {
        String path = agent.getWorkspacePath();
        if (path == null || path.isBlank()) {
            return null;
        }
        if (hostWorkspacesDir != null && !hostWorkspacesDir.isBlank() && path.startsWith("/workspace")) {
            String suffix = path.equals("/workspace") ? "" : path.substring("/workspace".length());
            return hostWorkspacesDir + suffix;
        }
        return path;
    }

    @SuppressWarnings("unchecked")
    private boolean canWriteWorkspace(Agent agent) {
        String json = agent.getPermissionsJson();
        if (json == null || json.isBlank()) {
            return true;
        }
        try {
            Map<String, Object> perms = objectMapper.readValue(json, Map.class);
            Object fs = perms.get("filesystem");
            if (fs instanceof Map) {
                Object write = ((Map<String, Object>) fs).get("write");
                if (write instanceof Boolean) {
                    return (Boolean) write;
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse permissions for write check: {}", e.getMessage());
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseResources(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            return parsed != null ? parsed : Map.of();
        } catch (Exception e) {
            log.warn("Failed to parse resources JSON: {}", e.getMessage());
            return Map.of();
        }
    }

    private long parseMemory(String memoryStr) {
        memoryStr = memoryStr.toUpperCase().trim();
        if (memoryStr.endsWith("G") || memoryStr.endsWith("GB")) {
            return Long.parseLong(memoryStr.replaceAll("[^0-9]", "")) * 1024 * 1024 * 1024;
        } else if (memoryStr.endsWith("M") || memoryStr.endsWith("MB")) {
            return Long.parseLong(memoryStr.replaceAll("[^0-9]", "")) * 1024 * 1024;
        } else if (memoryStr.endsWith("K") || memoryStr.endsWith("KB")) {
            return Long.parseLong(memoryStr.replaceAll("[^0-9]", "")) * 1024;
        }
        return Long.parseLong(memoryStr);
    }
}