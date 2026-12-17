package me.giangnguyen.attendancetracker.attendance;

import org.springframework.data.repository.Repository;

import java.util.UUID;

public interface WorkDayRepository extends Repository<WorkDay, UUID> {
    boolean existsByProjectId(UUID projectId);
}
