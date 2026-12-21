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
    @Query("""
            select s from WorkSchedule s
            join fetch s.workDay d left join fetch s.event
            where d.user.id = :userId and d.workDate between :start and :end
              and s.status <> 'CANCELLED' and d.status <> 'LEAVE'
            order by d.workDate, s.scheduledTime, s.id
            """)
    List<WorkSchedule> findMonthlySchedules(@Param("userId") UUID userId,
            @Param("start") LocalDate start, @Param("end") LocalDate end);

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
