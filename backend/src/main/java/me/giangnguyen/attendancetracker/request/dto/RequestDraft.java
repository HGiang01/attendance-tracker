package me.giangnguyen.attendancetracker.request.dto;

import jakarta.validation.constraints.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record RequestDraft(
        @NotNull UUID requestTypeId,
        @NotNull OffsetDateTime startAt,
        @NotNull OffsetDateTime endAt,
        @Size(max = 4000) String reason,
        UUID projectId,
        UUID shiftId,
        @NotNull @Size(max = 10) List<@NotBlank @Size(max = 2048) String> evidenceUrls) {}
