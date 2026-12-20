package me.giangnguyen.attendancetracker.attendance.schedule;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, UUID> {
    @EntityGraph(attributePaths = "event")
    List<WorkSchedule> findByWorkDayIdAndStatusNotOrderByScheduledTime(UUID dayId, String status);
}
