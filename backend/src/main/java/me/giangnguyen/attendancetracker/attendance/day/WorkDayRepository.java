package me.giangnguyen.attendancetracker.attendance.day;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkDayRepository extends JpaRepository<WorkDay, UUID> {
    @EntityGraph(attributePaths = "shift")
    List<WorkDay> findByUserIdAndWorkDateBetween(UUID userId, LocalDate start, LocalDate end);

    @NativeQuery("""
            select d.work_date as date, d.status, round(d.worked_minutes / 60.0, 2) as worked_hours,
                   case when d.status <> 'LEAVE' then (
                       select s.work_mode from work_schedules s
                       where s.work_day_id = d.id and s.status <> 'CANCELLED'
                       order by (s.work_mode = 'OVERTIME'), s.scheduled_time, s.id
                       limit 1
                   ) end as work_mode
            from work_days d
            where d.user_id = :userId and d.work_date between :startDate and :endDate
            order by d.work_date
            """)
    List<AttendanceMonthResponse.Day> findAttendanceDays(@Param("userId") UUID userId,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    Optional<WorkDay> findByUserIdAndWorkDate(UUID userId, LocalDate workDate);
}
