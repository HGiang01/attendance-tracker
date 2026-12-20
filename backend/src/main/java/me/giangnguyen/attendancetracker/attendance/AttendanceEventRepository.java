package me.giangnguyen.attendancetracker.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AttendanceEventRepository extends JpaRepository<AttendanceEvent, UUID> {
    boolean existsByWorkScheduleWorkDayProjectId(UUID projectId);
}
