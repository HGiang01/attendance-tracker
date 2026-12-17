package me.giangnguyen.attendancetracker.user.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record GetMeResponse(
        UUID id,
        String fullName,
        String email,
        String citizenId,
        String phoneNumber,
        UUID positionId,
        UUID managerId,
        UUID projectId,
        UUID shiftId,
        String defaultWorkMode,
        String role,
        Boolean isAttendanceRequired,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
