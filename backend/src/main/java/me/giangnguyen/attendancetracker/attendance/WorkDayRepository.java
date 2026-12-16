package me.giangnguyen.attendancetracker.attendance;

import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface WorkDayRepository extends Repository<WorkDay, UUID> {
    @NativeQuery("SELECT EXISTS (SELECT 1 FROM work_days WHERE project_id = :projectId)")
    boolean existsByProjectId(@Param("projectId") UUID projectId);
}
