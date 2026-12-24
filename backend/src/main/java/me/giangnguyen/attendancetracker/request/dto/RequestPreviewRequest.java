package me.giangnguyen.attendancetracker.request.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RequestPreviewRequest(
        @NotNull UUID formId,
        @NotNull OffsetDateTime startAt,
        @NotNull OffsetDateTime endAt,
        UUID projectId,
        UUID shiftId
) {}
