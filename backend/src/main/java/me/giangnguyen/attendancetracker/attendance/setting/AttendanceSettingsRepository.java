package me.giangnguyen.attendancetracker.attendance.setting;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

/** The table accepts only one row, which its migration creates, so no query needs an ID. */
public interface AttendanceSettingsRepository extends JpaRepository<AttendanceSettings, Short> {
    @Query("select s from AttendanceSettings s")
    Optional<AttendanceSettings> findSettings();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AttendanceSettings s")
    Optional<AttendanceSettings> findSettingsForUpdate();
}
