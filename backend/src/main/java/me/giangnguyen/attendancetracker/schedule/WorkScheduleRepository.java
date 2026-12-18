package me.giangnguyen.attendancetracker.schedule;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, UUID> {
    @EntityGraph(attributePaths = "request")
    List<WorkSchedule> findAllByUserIdAndWorkDateAndRequestStatus(UUID userId, LocalDate workDate, String status);
}
