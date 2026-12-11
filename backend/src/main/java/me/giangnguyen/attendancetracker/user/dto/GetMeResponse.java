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
        String role,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
