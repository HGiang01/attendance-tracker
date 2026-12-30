package me.giangnguyen.attendancetracker.admin.dto;

public record MonthDataCountResponse(
        long workDays,
        long schedules,
        long events,
        long requests,
        long pendingRequests,
        long approvals,
        long files
) {}
