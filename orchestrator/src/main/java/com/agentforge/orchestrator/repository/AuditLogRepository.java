package com.agentforge.orchestrator.repository;

import com.agentforge.orchestrator.entity.AuditLog;
import com.agentforge.orchestrator.model.AuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    Page<AuditLog> findByUserId(UUID userId, Pageable pageable);

    Page<AuditLog> findByAgentId(UUID agentId, Pageable pageable);

    Page<AuditLog> findByAction(AuditAction action, Pageable pageable);

    Page<AuditLog> findByResourceTypeAndResourceId(String resourceType, String resourceId, Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.timestamp >= :start AND a.timestamp <= :end ORDER BY a.timestamp DESC")
    Page<AuditLog> findByTimestampBetween(@Param("start") Instant start, @Param("end") Instant end, Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.userId = :userId AND a.timestamp >= :start ORDER BY a.timestamp DESC")
    Page<AuditLog> findByUserIdAndTimestampAfter(@Param("userId") UUID userId, @Param("start") Instant start, Pageable pageable);

    @Query("SELECT COUNT(a) FROM AuditLog a WHERE a.success = false AND a.timestamp >= :start")
    long countFailedActionsSince(@Param("start") Instant start);

    @Query("SELECT COUNT(a) FROM AuditLog a WHERE a.timestamp >= :start")
    long countByTimestampAfter(@Param("start") Instant start);

    List<AuditLog> findTop100ByOrderByTimestampDesc();
}