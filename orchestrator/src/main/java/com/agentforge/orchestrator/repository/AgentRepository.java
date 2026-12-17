package com.agentforge.orchestrator.repository;

import com.agentforge.orchestrator.entity.Agent;
import com.agentforge.orchestrator.model.AgentRole;
import com.agentforge.orchestrator.model.AgentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AgentRepository extends JpaRepository<Agent, UUID> {

    Page<Agent> findByProjectId(UUID projectId, Pageable pageable);

    Page<Agent> findByRole(AgentRole role, Pageable pageable);

    Page<Agent> findByStatus(AgentStatus status, Pageable pageable);

    List<Agent> findByStatusIn(List<AgentStatus> statuses);

    List<Agent> findByProjectIdAndStatusIn(UUID projectId, List<AgentStatus> statuses);

    Optional<Agent> findByContainerId(String containerId);

    Optional<Agent> findByContainerName(String containerName);

    List<Agent> findByRoleAndStatusIn(AgentRole role, List<AgentStatus> statuses);

    Page<Agent> findByProjectIdAndRole(UUID projectId, AgentRole role, Pageable pageable);

    @Query("SELECT a FROM Agent a WHERE a.lastHeartbeat < :threshold AND a.status = :runningStatus")
    List<Agent> findStaleAgents(@Param("threshold") Instant threshold, @Param("runningStatus") AgentStatus runningStatus);

    @Query("SELECT COUNT(a) FROM Agent a WHERE a.projectId = :projectId AND a.status = :status")
    long countByProjectIdAndStatus(@Param("projectId") UUID projectId, @Param("status") AgentStatus status);

    @Query("SELECT a FROM Agent a WHERE a.projectId = :projectId ORDER BY a.createdAt DESC")
    List<Agent> findByProjectIdOrderByCreatedAtDesc(@Param("projectId") UUID projectId);

    boolean existsByNameAndProjectId(String name, UUID projectId);
}