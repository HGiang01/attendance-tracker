package me.giangnguyen.attendancetracker.request.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RequestLimitQuery(
        @NotNull UUID formId,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        UUID projectId,
        UUID shiftId
) {}
