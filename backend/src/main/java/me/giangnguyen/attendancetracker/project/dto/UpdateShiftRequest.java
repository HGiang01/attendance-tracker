package me.giangnguyen.attendancetracker.project.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

public record UpdateShiftRequest(
        UUID id,
        @NotBlank String name,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        LocalTime breakStartTime,
        LocalTime breakEndTime,
        @NotEmpty Set<@NotNull @Min(1) @Max(7) Integer> workingDays
) implements ShiftRequest {
}
