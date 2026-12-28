package me.giangnguyen.attendancetracker.project.shift;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {
    @EntityGraph(attributePaths = "project")
    Optional<Shift> findByIdAndProjectId(UUID shiftId, UUID projectId);

    Optional<Shift> findFirstByProjectIdOrderByStartTimeAscIdAsc(UUID projectId);
}
