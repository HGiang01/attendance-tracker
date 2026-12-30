package me.giangnguyen.attendancetracker.admin.dto;

import me.giangnguyen.attendancetracker.user.type.UserStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AdminUserResponse(
        UUID id,
        String fullName,
        String email,
        String phoneNumber,
        String role,
        UserStatus status,
        Reference position,
        short positionLevel,
        Reference manager,
        Reference project,
        Reference shift,
        String workMode,
        long pendingApprovals,
        OffsetDateTime createdAt
) {
    public record Reference(UUID id, String name) {}
}
