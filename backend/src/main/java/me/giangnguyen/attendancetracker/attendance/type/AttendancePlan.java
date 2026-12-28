package me.giangnguyen.attendancetracker.attendance.type;

import me.giangnguyen.attendancetracker.attendance.day.WorkDay;
import me.giangnguyen.attendancetracker.attendance.schedule.WorkSchedule;

import java.util.List;

public record AttendancePlan(WorkDay workDay, List<WorkSchedule> schedules) {
}
