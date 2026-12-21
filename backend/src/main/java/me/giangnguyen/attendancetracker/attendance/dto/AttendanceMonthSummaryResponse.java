package me.giangnguyen.attendancetracker.attendance.dto;

import java.time.LocalDate;
import java.util.List;

public record AttendanceMonthSummaryResponse(List<Day> days) {
    public record Day(LocalDate date, String status, String workMode,
                      double earlyArrivalHours, double lateArrivalHours, double regularHours,
                      double breakHours, double earlyDepartureHours, double lateDepartureHours,
                      double overtimeHours) {}
}
