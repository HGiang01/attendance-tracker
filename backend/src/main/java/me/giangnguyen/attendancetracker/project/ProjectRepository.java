package me.giangnguyen.attendancetracker.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    // Find all projects with their shifts eagerly loaded, ordered by name ascending
    @EntityGraph(attributePaths = "projectShifts.shift")
    List<Project> findAllByOrderByNameAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findForUpdateById(@Param("id") UUID id);
}
