package me.giangnguyen.attendancetracker.project.dto;

import java.time.LocalTime;
import java.util.UUID;

public record ShiftResponse(
        UUID id, String name, String workMode, LocalTime startTime, LocalTime endTime,
        LocalTime breakStartTime, LocalTime breakEndTime
) {}
