package me.giangnguyen.attendancetracker.schedule;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface WorkScheduleRepository extends Repository<WorkSchedule, UUID> {
    @EntityGraph(attributePaths = "request")
    Optional<WorkSchedule> findByUserIdAndWorkDateAndRequestStatus(UUID userId, LocalDate workDate, String status);
}
