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
            where d.user.position.level in (0, 1) and d.workDate between :start and :end
              and s.workMode = 'OVERTIME' and s.status <> 'CANCELLED'
            order by d.id, s.scheduledTime, s.id
            """)
    List<WorkSchedule> findOvertimeSchedulesForAllUsersByMonth(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select s from WorkSchedule s
            join fetch s.workDay d left join fetch s.event
            where d.user.position.level in (0, 1) and d.workDate between :start and :end
              and s.status <> 'CANCELLED'
            order by d.id, s.scheduledTime, s.id
            """)
    List<WorkSchedule> findSchedulesForAllUsersByMonth(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select s from WorkSchedule s
            join fetch s.workDay d left join fetch s.event
            where d.user.id = :userId and d.workDate between :start and :end
              and s.status <> 'CANCELLED'
            order by d.workDate, s.scheduledTime, s.id
            """)
    List<WorkSchedule> findMonthlySchedules(@Param("userId") UUID userId,
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Modifying
    @Query("""
            delete from WorkSchedule s where s.workDay.id in (
                select d.id from WorkDay d where d.workDate between :start and :end)
            """)
    int deleteSchedulesInPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);

    @EntityGraph(attributePaths = "event")
    List<WorkSchedule> findByWorkDayIdAndStatusNotOrderByScheduledTime(UUID dayId, String status);

    @Transactional
    @Modifying
    @Query(value = """
            WITH missed_schedules AS (
                UPDATE work_schedules s
                SET status = 'MISSED'
                WHERE s.status = 'WAITING'
                  AND EXISTS (
                      SELECT 1
                      FROM work_days d
                      WHERE d.id = s.work_day_id
                        AND d.work_date < :today
                        AND (d.status <> 'LEAVE' OR s.work_mode = 'OVERTIME')
                  )
                  AND NOT EXISTS (
                      SELECT 1
                      FROM attendance_events e
                      WHERE e.work_schedule_id = s.id
                  )
                RETURNING s.work_day_id, s.work_mode
            )
            UPDATE work_days
            SET status = 'INCOMPLETE'
            WHERE status IN ('PENDING', 'IN_PROGRESS')
              AND id IN (SELECT work_day_id FROM missed_schedules WHERE work_mode <> 'OVERTIME')
            """, nativeQuery = true)
    void markMissedSchedulesBefore(@Param("today") LocalDate today);
}
