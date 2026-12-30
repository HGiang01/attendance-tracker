package me.giangnguyen.attendancetracker.attendance.day;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthResponse;
import me.giangnguyen.attendancetracker.attendance.dto.AttendanceMonthTotalsResponse;
import me.giangnguyen.attendancetracker.attendance.type.MonthAttendanceCount;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkDayRepository extends JpaRepository<WorkDay, UUID> {
    @Query("""
            select distinct p.id, p.name from WorkDay d join d.project p
            where d.user.position.level in (0, 1) and d.workDate between :start and :end
            order by p.name, p.id
            """)
    List<AttendanceMonthTotalsResponse.ProjectOption> findAttendanceProjectsByMonth(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select distinct u.id, u.fullName from WorkDay d join d.user u
            where u.position.level in (0, 1) and d.workDate between :start and :end
            order by u.fullName, u.id
            """)
    List<AttendanceMonthTotalsResponse.UserOption> findAttendanceUsersByMonth(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select d from WorkDay d
            where d.user.position.level in (0, 1) and d.workDate between :start and :end
            """)
    List<WorkDay> findWorkDaysForAllUsersByMonth(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @EntityGraph(attributePaths = "shift")
    List<WorkDay> findByUserIdAndWorkDateBetween(UUID userId, LocalDate start, LocalDate end);

    @NativeQuery("""
            select d.work_date as date, d.status, round(d.worked_minutes / 60.0, 2) as worked_hours,
                   (
                       select s.work_mode from work_schedules s
                       where s.work_day_id = d.id and s.status <> 'CANCELLED'
                       order by (s.work_mode = 'OVERTIME'), s.scheduled_time, s.id
                       limit 1
                   ) as work_mode
            from work_days d
            where d.user_id = :userId and d.work_date between :startDate and :endDate
            order by d.work_date
            """)
    List<AttendanceMonthResponse.Day> findAttendanceDays(@Param("userId") UUID userId,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    Optional<WorkDay> findByUserIdAndWorkDate(UUID userId, LocalDate workDate);

    @NativeQuery("""
            SELECT count(DISTINCT d.id) AS work_days, count(s.id) AS schedules,
                   count(e.id) AS events, count(e.photo_url) AS files
            FROM work_days d
            LEFT JOIN work_schedules s ON s.work_day_id = d.id
            LEFT JOIN attendance_events e ON e.work_schedule_id = s.id
            WHERE d.work_date BETWEEN :start AND :end
            """)
    MonthAttendanceCount countAttendanceInPeriod(
            @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Modifying
    @Query("delete from WorkDay d where d.workDate between :start and :end")
    int deleteWorkDaysInPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);
}
