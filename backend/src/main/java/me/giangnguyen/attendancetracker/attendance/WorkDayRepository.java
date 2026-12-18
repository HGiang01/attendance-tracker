package me.giangnguyen.attendancetracker.attendance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface WorkDayRepository extends JpaRepository<WorkDay, UUID> {
    Optional<WorkDay> findByUserIdAndWorkDate(UUID userId, LocalDate workDate);

    boolean existsByProjectId(UUID projectId);
}
