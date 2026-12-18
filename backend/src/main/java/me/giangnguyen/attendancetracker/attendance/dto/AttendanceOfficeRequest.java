package me.giangnguyen.attendancetracker.attendance.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AttendanceOfficeRequest(
        @NotNull BigDecimal latitude,
        @NotNull BigDecimal longitude
) {
}
