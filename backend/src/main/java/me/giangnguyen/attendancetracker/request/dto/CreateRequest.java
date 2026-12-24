package me.giangnguyen.attendancetracker.request.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CreateRequest(
        @NotNull UUID formId,
        @NotNull OffsetDateTime startAt,
        @NotNull OffsetDateTime endAt,
        UUID projectId,
        UUID shiftId,
        @Size(max = 4000) String reason,
        @NotNull UUID approverId
) {}
