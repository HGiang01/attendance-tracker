package me.giangnguyen.attendancetracker.project.dto;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record SignupProject(UUID id, String name, List<ShiftOption> shifts) {
    public record ShiftOption(UUID id, String name, LocalTime startTime, LocalTime endTime, List<Integer> workingDays) {}
}
