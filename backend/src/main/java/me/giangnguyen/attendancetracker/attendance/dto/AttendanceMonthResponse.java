package me.giangnguyen.attendancetracker.attendance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AttendanceMonthResponse(List<Day> days) {
    public record Day(LocalDate date, String status, BigDecimal workedHours, String workMode) {}
}
