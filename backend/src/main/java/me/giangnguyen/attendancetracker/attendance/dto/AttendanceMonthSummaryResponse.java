package me.giangnguyen.attendancetracker.attendance.dto;

import java.time.LocalDate;
import java.util.List;

public record AttendanceMonthSummaryResponse(int completedDays, int incompleteDays, int leaveDays, List<Day> days) {
    public record Day(LocalDate date, String status, String workMode,
                      String checkInStatus, String checkOutStatus, List<TimeRange> ranges) {}

    public record TimeRange(String category, Integer startSecond, int durationSeconds) {}
}
