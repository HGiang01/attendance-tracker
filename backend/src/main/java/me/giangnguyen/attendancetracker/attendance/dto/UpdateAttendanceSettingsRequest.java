package me.giangnguyen.attendancetracker.attendance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateAttendanceSettingsRequest(
        @NotNull @Min(5) @Max(1000) Integer officeRadiusMeters,
        @NotNull @Min(0) @Max(120) Integer graceWindowMinutes,
        @NotNull @Min(1) @Max(60) Integer punchWindowMinutes
) {}
