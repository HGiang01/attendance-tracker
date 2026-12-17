package me.giangnguyen.attendancetracker.attendance;

import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface WorkDayRepository extends Repository<WorkDay, UUID> {
    Optional<WorkDay> findByUserIdAndWorkDate(UUID userId, LocalDate workDate);

    WorkDay save(WorkDay day);

    boolean existsByProjectId(UUID projectId);
}
