package me.giangnguyen.attendancetracker.attendance.schedule;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, UUID> {
    @EntityGraph(attributePaths = "event")
    List<WorkSchedule> findByWorkDayIdAndStatusNotOrderByScheduledTime(UUID dayId, String status);

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE work_schedules s SET status = 'MISSED'
            FROM work_days d
            WHERE s.work_day_id = d.id AND d.work_date < :today AND d.status <> 'LEAVE'
              AND s.status = 'WAITING'
              AND NOT EXISTS (SELECT 1 FROM attendance_events e WHERE e.work_schedule_id = s.id)
            """, nativeQuery = true)
    int markMissedSchedulesBefore(@Param("today") LocalDate today);
}
