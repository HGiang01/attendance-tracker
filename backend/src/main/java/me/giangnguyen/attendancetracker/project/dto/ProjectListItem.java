package me.giangnguyen.attendancetracker.project.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ProjectListItem(
        @JsonUnwrapped ProjectResponse project,
        UUID createdById,
        String createdByFullName,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
