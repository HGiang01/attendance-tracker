package me.giangnguyen.attendancetracker.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record UpdateUserAssignmentRequest(
        @NotNull UUID positionId,
        UUID managerId,
        @NotNull UUID projectId,
        @NotNull UUID shiftId,
        @NotNull @Pattern(regexp = "OFFICE|FIELD") String workMode
) {}
