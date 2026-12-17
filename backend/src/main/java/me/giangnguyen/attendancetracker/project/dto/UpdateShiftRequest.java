package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.UUID;

public record UpdateShiftRequest(
        UUID id,
        @NotBlank String name,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        LocalTime breakStartTime,
        LocalTime breakEndTime
) implements ShiftRequest {
}
