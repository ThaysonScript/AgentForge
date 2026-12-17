package com.agentforge.orchestrator.repository;

import com.agentforge.orchestrator.entity.Task;
import com.agentforge.orchestrator.model.TaskStatus;
import com.agentforge.orchestrator.model.TaskType;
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
public interface TaskRepository extends JpaRepository<Task, UUID> {

    Page<Task> findByProjectId(UUID projectId, Pageable pageable);

    Page<Task> findByAgentId(UUID agentId, Pageable pageable);

    Page<Task> findByProjectIdAndAgentId(UUID projectId, UUID agentId, Pageable pageable);

    Page<Task> findByStatus(TaskStatus status, Pageable pageable);

    List<Task> findByStatusIn(List<TaskStatus> statuses);

    List<Task> findByAgentIdAndStatusIn(UUID agentId, List<TaskStatus> statuses);

    List<Task> findByProjectIdAndStatusIn(UUID projectId, List<TaskStatus> statuses);

    @Query("SELECT t FROM Task t WHERE t.agentId = :agentId AND t.status IN :activeStatuses ORDER BY t.priority DESC, t.createdAt ASC")
    List<Task> findActiveTasksForAgent(@Param("agentId") UUID agentId, @Param("activeStatuses") List<TaskStatus> activeStatuses);

    @Query("SELECT t FROM Task t WHERE t.status = :pendingStatus AND t.agentId IS NULL ORDER BY t.priority DESC, t.createdAt ASC")
    List<Task> findUnassignedPendingTasks(@Param("pendingStatus") TaskStatus pendingStatus);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.agentId = :agentId AND t.status = :status")
    long countByAgentIdAndStatus(@Param("agentId") UUID agentId, @Param("status") TaskStatus status);

    @Query("SELECT t FROM Task t WHERE t.parentTaskId = :parentId ORDER BY t.createdAt ASC")
    List<Task> findSubTasks(@Param("parentId") UUID parentId);

    @Query("SELECT t FROM Task t WHERE t.expiresAt < :now AND t.status NOT IN :terminalStatuses")
    List<Task> findExpiredTasks(@Param("now") Instant now, @Param("terminalStatuses") List<TaskStatus> terminalStatuses);
}