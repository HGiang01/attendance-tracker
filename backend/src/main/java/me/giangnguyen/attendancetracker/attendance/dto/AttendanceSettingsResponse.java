package me.giangnguyen.attendancetracker.attendance.dto;

public record AttendanceSettingsResponse(int officeRadiusMeters, int graceWindowMinutes, int punchWindowMinutes) {}
