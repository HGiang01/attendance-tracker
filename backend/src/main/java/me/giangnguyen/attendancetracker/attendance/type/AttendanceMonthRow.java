package me.giangnguyen.attendancetracker.attendance.type;

import java.util.List;

/** One employee's line in the monthly timesheet, with one mark per day of the month. */
public record AttendanceMonthRow(String fullName, String position, List<String> marks) {}
