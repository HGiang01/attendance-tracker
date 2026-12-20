package me.giangnguyen.attendancetracker.user.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PendingUserResponse(
        UUID id,
        OffsetDateTime createdAt,
        PersonalInfo personal,
        PositionDetails position,
        ManagerDetails manager,
        WorkDetails work,
        ProjectDetails project,
        ShiftDetails shift
) {
    public record PersonalInfo(String fullName, String email, String citizenId, String phoneNumber) {}

    public record PositionDetails(UUID id, String name, Short level) {}

    public record ManagerDetails(UUID id, String fullName) {}

    public record WorkDetails(String role, String mode, Boolean isAttendanceRequired) {}

    public record ProjectDetails(UUID id, String name, String location, LocalDate startDate, LocalDate endDate) {}

    public record ShiftDetails(
            UUID id,
            String name,
            LocalTime startTime,
            LocalTime endTime,
            LocalTime breakStartTime,
            LocalTime breakEndTime, List<Integer> workingDays
    ) {}
}
