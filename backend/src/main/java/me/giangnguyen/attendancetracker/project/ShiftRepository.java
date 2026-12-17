package me.giangnguyen.attendancetracker.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface ShiftRepository extends Repository<Shift, UUID> {
    @EntityGraph(attributePaths = "project")
    Optional<Shift> findByIdAndProjectId(UUID shiftId, UUID projectId);
}
