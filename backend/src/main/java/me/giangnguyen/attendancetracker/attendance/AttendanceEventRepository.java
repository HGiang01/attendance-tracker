package me.giangnguyen.attendancetracker.attendance;

import java.time.LocalDate;
import me.giangnguyen.attendancetracker.common.type.StoredFileMonth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AttendanceEventRepository extends JpaRepository<AttendanceEvent, UUID> {
    boolean existsByWorkScheduleWorkDayProjectId(UUID projectId);

    @Query("""
            select e.photoUrl from AttendanceEvent e
            where e.photoUrl is not null and e.workSchedule.workDay.workDate between :start and :end
            """)
    List<String> findPhotoKeysInPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);

    @NativeQuery("""
            SELECT e.photo_url AS object_key, to_char(d.work_date, 'YYYY-MM') AS month
            FROM attendance_events e
            JOIN work_schedules s ON s.id = e.work_schedule_id
            JOIN work_days d ON d.id = s.work_day_id
            WHERE e.photo_url IS NOT NULL
            """)
    List<StoredFileMonth> findPhotoMonths();

    @Modifying
    @Query("""
            delete from AttendanceEvent e where e.workSchedule.id in (
                select s.id from WorkSchedule s where s.workDay.workDate between :start and :end)
            """)
    int deleteEventsInPeriod(@Param("start") LocalDate start, @Param("end") LocalDate end);
}
