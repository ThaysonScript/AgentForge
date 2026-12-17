package com.agentforge.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentPermissions {

    @JsonProperty("filesystem")
    @Builder.Default
    private FilesystemPermissions filesystem = FilesystemPermissions.builder().build();

    @JsonProperty("terminal")
    @Builder.Default
    private TerminalPermissions terminal = TerminalPermissions.builder().build();

    @JsonProperty("git")
    @Builder.Default
    private GitPermissions git = GitPermissions.builder().build();

    @JsonProperty("network")
    @Builder.Default
    private NetworkPermissions network = NetworkPermissions.builder().build();

    @JsonProperty("docker")
    @Builder.Default
    private DockerPermissions docker = DockerPermissions.builder().build();

    @JsonProperty("approval")
    @Builder.Default
    private ApprovalPolicy approval = ApprovalPolicy.builder().build();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FilesystemPermissions {
        @Builder.Default
        private boolean read = true;
        @Builder.Default
        private boolean write = false;
        @Builder.Default
        private boolean execute = false;
        private String[] allowedPaths = new String[0];
        private String[] deniedPaths = new String[0];
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TerminalPermissions {
        @Builder.Default
        private boolean execute = false;
        private String[] allowedCommands = new String[0];
        private String[] deniedCommands = new String[0];
        @Builder.Default
        private int maxConcurrentSessions = 1;
        @Builder.Default
        private int sessionTimeoutMinutes = 60;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GitPermissions {
        @Builder.Default
        private boolean read = true;
        @Builder.Default
        private boolean commit = false;
        @Builder.Default
        private boolean push = false;
        @Builder.Default
        private boolean pull = false;
        @Builder.Default
        private boolean branch = false;
        @Builder.Default
        private boolean tag = false;
        private String[] allowedRemotes = new String[0];
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NetworkPermissions {
        @Builder.Default
        private NetworkAccessLevel internet = NetworkAccessLevel.RESTRICTED;
        @Builder.Default
        private boolean lan = false;
        @Builder.Default
        private boolean otherAgents = false;
        private String[] allowedDomains = new String[0];
        private String[] allowedIPs = new String[0];
        @Builder.Default
        private boolean dnsResolution = true;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DockerPermissions {
        @Builder.Default
        private boolean manageContainers = false;
        @Builder.Default
        private boolean manageImages = false;
        @Builder.Default
        private boolean manageNetworks = false;
        @Builder.Default
        private boolean manageVolumes = false;
        @Builder.Default
        private boolean execInContainers = false;
        private String[] allowedImages = new String[0];
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApprovalPolicy {
        private String[] requiredFor = new String[0];
        @Builder.Default
        private boolean autoApproveLowRisk = false;
        @Builder.Default
        private int approvalTimeoutMinutes = 30;
    }

    public enum NetworkAccessLevel {
        NONE, RESTRICTED, FULL
    }

    // Default permissions per role
    public static AgentPermissions forRole(AgentRole role) {
        return switch (role) {
            case DEVELOPER -> AgentPermissions.builder()
                    .filesystem(FilesystemPermissions.builder().read(true).write(true).execute(true).build())
                    .terminal(TerminalPermissions.builder().execute(true).maxConcurrentSessions(3).build())
                    .git(GitPermissions.builder().read(true).commit(true).pull(true).branch(true).build())
                    .network(NetworkPermissions.builder().internet(NetworkAccessLevel.RESTRICTED).build())
                    .approval(ApprovalPolicy.builder()
                            .requiredFor(new String[]{"git_push", "external_api", "install_dependencies"})
                            .build())
                    .build();

            case REVIEWER -> AgentPermissions.builder()
                    .filesystem(FilesystemPermissions.builder().read(true).write(false).build())
                    .terminal(TerminalPermissions.builder().execute(false).build())
                    .git(GitPermissions.builder().read(true).build())
                    .network(NetworkPermissions.builder().internet(NetworkAccessLevel.RESTRICTED).build())
                    .build();

            case TESTER -> AgentPermissions.builder()
                    .filesystem(FilesystemPermissions.builder().read(true).write(false).execute(true).build())
                    .terminal(TerminalPermissions.builder().execute(true).maxConcurrentSessions(2)
                            .allowedCommands(new String[]{"mvn", "gradle", "npm", "pytest", "go test", "cargo test"}).build())
                    .git(GitPermissions.builder().read(true).pull(true).build())
                    .network(NetworkPermissions.builder().internet(NetworkAccessLevel.RESTRICTED).build())
                    .approval(ApprovalPolicy.builder()
                            .requiredFor(new String[]{"install_dependencies"})
                            .build())
                    .build();

            case DEVOPS -> AgentPermissions.builder()
                    .filesystem(FilesystemPermissions.builder().read(true).write(true).execute(true).build())
                    .terminal(TerminalPermissions.builder().execute(true).maxConcurrentSessions(5).build())
                    .git(GitPermissions.builder().read(true).commit(true).push(true).pull(true).branch(true).tag(true).build())
                    .network(NetworkPermissions.builder().internet(NetworkAccessLevel.RESTRICTED).lan(true).build())
                    .docker(DockerPermissions.builder()
                            .manageContainers(true).manageImages(true).manageNetworks(true)
                            .manageVolumes(true).execInContainers(true).build())
                    .approval(ApprovalPolicy.builder()
                            .requiredFor(new String[]{"docker_host_access", "network_config", "deploy"})
                            .build())
                    .build();

            case CUSTOM -> AgentPermissions.builder().build();
        };
    }
}