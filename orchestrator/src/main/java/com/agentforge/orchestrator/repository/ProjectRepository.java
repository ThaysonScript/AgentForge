package com.agentforge.orchestrator.repository;

import com.agentforge.orchestrator.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    Page<Project> findByOwnerId(UUID ownerId, Pageable pageable);

    List<Project> findByOwnerIdOrderByLastAccessedAtDesc(UUID ownerId);

    Optional<Project> findByNameAndOwnerId(String name, UUID ownerId);

    boolean existsByGitUrl(String gitUrl);

    @Query("SELECT p FROM Project p WHERE p.active = true AND p.ownerId = :ownerId ORDER BY p.lastAccessedAt DESC")
    List<Project> findActiveByOwnerId(@Param("ownerId") UUID ownerId);

    @Query("SELECT p FROM Project p WHERE p.gitUrl = :gitUrl AND p.active = true")
    Optional<Project> findActiveByGitUrl(@Param("gitUrl") String gitUrl);
}