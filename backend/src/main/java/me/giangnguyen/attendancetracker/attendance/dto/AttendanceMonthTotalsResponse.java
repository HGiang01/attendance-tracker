package me.giangnguyen.attendancetracker.attendance.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AttendanceMonthTotalsResponse(List<ProjectOption> projects, List<UserOption> users, List<Total> totals) {
    public record ProjectOption(UUID id, String name) {}
    public record UserOption(UUID id, String fullName) {}
    public record Total(UUID userId, int workDays, BigDecimal overtimeHours) {}
}
